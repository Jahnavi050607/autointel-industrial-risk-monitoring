package com.autointel.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.autointel.config.AppProperties;
import com.autointel.model.DatasetMetaEntity;
import com.autointel.model.InventoryEntity;
import com.autointel.model.MachineStatusEntity;
import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.MaterialSupplierEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.ProductionOrderEntity;
import com.autointel.model.QualityInspectionEntity;
import com.autointel.model.WorkforceShiftEntity;
import com.autointel.repository.DatasetMetaRepository;
import com.autointel.repository.InventoryRepository;
import com.autointel.repository.MachineStatusRepository;
import com.autointel.repository.MaintenanceRecordRepository;
import com.autointel.repository.MaterialSupplierRepository;
import com.autointel.repository.ProductionLogRepository;
import com.autointel.repository.ProductionOrderRepository;
import com.autointel.repository.QualityInspectionRepository;
import com.autointel.repository.WorkforceShiftRepository;
import com.autointel.service.DataValidationService.DateFormatSpec;
import com.autointel.service.DataValidationService.DetectionResult;
import com.autointel.service.DataValidationService.ParsedCsv;

@Service
public class DataLoaderService {

    private final AppProperties props;
    private final DataValidationService validation;
    private final ProductionLogRepository productionLogRepo;
    private final MachineStatusRepository machineStatusRepo;
    private final MaintenanceRecordRepository maintenanceRepo;
    private final MaterialSupplierRepository materialSupplierRepo;
    private final InventoryRepository inventoryRepo;
    private final QualityInspectionRepository qualityRepo;
    private final WorkforceShiftRepository workforceRepo;
    private final ProductionOrderRepository orderRepo;
    private final DatasetMetaRepository metaRepo;

    private final Object lock = new Object();
    private volatile FactoryData state = new FactoryData();

    public DataLoaderService(
            AppProperties props,
            DataValidationService validation,
            ProductionLogRepository productionLogRepo,
            MachineStatusRepository machineStatusRepo,
            MaintenanceRecordRepository maintenanceRepo,
            MaterialSupplierRepository materialSupplierRepo,
            InventoryRepository inventoryRepo,
            QualityInspectionRepository qualityRepo,
            WorkforceShiftRepository workforceRepo,
            ProductionOrderRepository orderRepo,
            DatasetMetaRepository metaRepo) {
        this.props = props;
        this.validation = validation;
        this.productionLogRepo = productionLogRepo;
        this.machineStatusRepo = machineStatusRepo;
        this.maintenanceRepo = maintenanceRepo;
        this.materialSupplierRepo = materialSupplierRepo;
        this.inventoryRepo = inventoryRepo;
        this.qualityRepo = qualityRepo;
        this.workforceRepo = workforceRepo;
        this.orderRepo = orderRepo;
        this.metaRepo = metaRepo;
    }

    public Path getDataDir() {
        return props.resolveDataPath();
    }

    public Path getUploadDir() {
        return props.resolveUploadPath();
    }

    public FactoryData getData() {
        if (state.getLoadedAt() == null) {
            loadAll();
        }
        return state;
    }

    @Transactional
    public FactoryData loadAll() {
        try {
            Files.createDirectories(getDataDir());
            Files.createDirectories(getUploadDir());
        } catch (IOException ignored) {
        }

        Map<String, Path> found = new LinkedHashMap<>();
        List<Map<String, Object>> unmatched = new ArrayList<>();

        List<Path> csvFiles = List.of();
        try (var stream = Files.list(getDataDir())) {
            csvFiles = stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".csv"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException ignored) {
        }

        for (Path path : csvFiles) {
            String fileName = path.getFileName().toString();
            ParsedCsv csv;
            try {
                csv = validation.readCsv(path);
            } catch (Exception ex) {
                unmatched.add(Map.of("file", fileName, "reason", "Could not read: " + ex.getMessage()));
                continue;
            }
            DetectionResult det = validation.detectDataset(csv.columns(), fileName);
            if (det.key() == null) {
                unmatched.add(Map.of("file", fileName, "reason",
                        "Columns did not match any dataset (best match " + (int) (det.score() * 100) + "%)"));
                continue;
            }
            String key = det.key();
            boolean exact = fileName.equalsIgnoreCase(DataValidationService.SCHEMAS.get(key).filename());
            if (!found.containsKey(key) || exact) {
                if (found.containsKey(key)) {
                    unmatched.add(Map.of("file", found.get(key).getFileName().toString(),
                            "reason", "Another file was used for " + DataValidationService.SCHEMAS.get(key).label()));
                }
                found.put(key, path);
            } else {
                unmatched.add(Map.of("file", fileName,
                        "reason", "Another file was used for " + DataValidationService.SCHEMAS.get(key).label()));
            }
        }

        FactoryData next = new FactoryData();
        next.setUnmatched(unmatched);
        Instant now = Instant.now();

        for (var entry : found.entrySet()) {
            String key = entry.getKey();
            Path path = entry.getValue();
            try {
                ParsedCsv raw = validation.readCsv(path);
                Map<String, Object> report = validation.validate(raw, key);
                String fname = path.getFileName().toString();
                String modifiedAt = Files.getLastModifiedTime(path).toInstant().toString();
                report.put("file", fname);
                report.put("modified_at", modifiedAt);
                next.getReports().put(key, report);
                next.getFiles().put(key, fname);

                if (Boolean.TRUE.equals(report.get("valid"))) {
                    persistDataset(key, raw, next);
                }

                DatasetMetaEntity meta = metaRepo.findById(key).orElseGet(DatasetMetaEntity::new);
                meta.setDatasetKey(key);
                meta.setFilename(fname);
                meta.setModifiedAt(modifiedAt);
                meta.setLoadedAt(now);
                meta.setReport(report);
                metaRepo.save(meta);
            } catch (Exception ex) {
                Map<String, Object> errReport = new LinkedHashMap<>();
                errReport.put("dataset", key);
                errReport.put("label", DataValidationService.SCHEMAS.get(key).label());
                errReport.put("rows", 0);
                errReport.put("valid", false);
                errReport.put("missing_file", false);
                errReport.put("errors", List.of(Map.of("type", "read_error", "message", ex.getMessage())));
                errReport.put("warnings", List.of());
                next.getReports().put(key, errReport);
            }
        }

        for (var entry : DataValidationService.SCHEMAS.entrySet()) {
            String key = entry.getKey();
            if (!next.getReports().containsKey(key)) {
                Map<String, Object> missingReport = new LinkedHashMap<>();
                missingReport.put("dataset", key);
                missingReport.put("label", entry.getValue().label());
                missingReport.put("rows", 0);
                missingReport.put("valid", false);
                missingReport.put("missing_file", true);
                missingReport.put("errors", List.of(Map.of("type", "missing_file", "message", "No CSV found for " + entry.getValue().label())));
                missingReport.put("warnings", List.of());
                next.getReports().put(key, missingReport);
            }
        }

        next.setLoadedAt(now);
        synchronized (lock) {
            this.state = next;
        }
        return next;
    }

    private void persistDataset(String key, ParsedCsv csv, FactoryData target) {
        List<Map<String, String>> rows = csv.rows();
        switch (key) {
            case "production_logs" -> {
                DateFormatSpec fmt = validation.detectDateFormat(colVals(rows, "date"));
                List<ProductionLogEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    ProductionLogEntity e = new ProductionLogEntity();
                    e.setProductionId(r.get("production_id"));
                    e.setDate(validation.parseDate(r.get("date"), fmt));
                    e.setProductionLine(r.get("production_line"));
                    e.setPlannedUnits(parseInt(r.get("planned_units")));
                    e.setActualUnits(parseInt(r.get("actual_units")));
                    e.setShift(r.get("shift"));
                    e.setDepartment(r.get("department"));
                    e.setVehicleModel(r.get("vehicle_model"));
                    e.setProductionGap(parseInt(r.get("production_gap")));
                    e.setAchievementRate(parseDouble(r.get("achievement_rate")));
                    e.setSupervisor(r.get("supervisor"));
                    e.setRemarks(r.get("remarks"));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                productionLogRepo.deleteAllInBatch();
                productionLogRepo.saveAll(list);
                target.setProductionLogs(list);
            }
            case "machine_status" -> {
                DateFormatSpec fmt = validation.detectDateFormat(colVals(rows, "last_maintenance_date"));
                List<MachineStatusEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    MachineStatusEntity e = new MachineStatusEntity();
                    e.setMachineId(r.get("machine_id"));
                    e.setProductionLine(r.get("production_line"));
                    e.setTemperature(parseDouble(r.get("temperature")));
                    e.setVibration(parseDouble(r.get("vibration")));
                    e.setOperatingHours(parseDouble(r.get("operating_hours")));
                    e.setMachineStatus(r.get("machine_status"));
                    e.setLastMaintenanceDate(validation.parseDate(r.get("last_maintenance_date"), fmt));
                    e.setDepartment(r.get("department"));
                    e.setMachineType(r.get("machine_type"));
                    e.setMaintenanceIntervalDays(parseInt(r.get("maintenance_interval_days")));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                machineStatusRepo.deleteAllInBatch();
                machineStatusRepo.saveAll(list);
                target.setMachineStatus(list);
            }
            case "maintenance_records" -> {
                DateFormatSpec fmt = validation.detectDateFormat(colVals(rows, "maintenance_date"));
                List<MaintenanceRecordEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    MaintenanceRecordEntity e = new MaintenanceRecordEntity();
                    e.setMaintenanceId(r.get("maintenance_id"));
                    e.setMachineId(r.get("machine_id"));
                    e.setMaintenanceDate(validation.parseDate(r.get("maintenance_date"), fmt));
                    e.setMaintenanceType(r.get("maintenance_type"));
                    e.setDowntimeHours(parseDouble(r.get("downtime_hours")));
                    e.setMaintenanceStatus(r.get("maintenance_status"));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                maintenanceRepo.deleteAllInBatch();
                maintenanceRepo.saveAll(list);
                target.setMaintenanceRecords(list);
            }
            case "material_supplier" -> {
                DateFormatSpec fmtExp = validation.detectDateFormat(colVals(rows, "expected_delivery_date"));
                DateFormatSpec fmtAct = validation.detectDateFormat(colVals(rows, "actual_delivery_date"));
                List<MaterialSupplierEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    MaterialSupplierEntity e = new MaterialSupplierEntity();
                    e.setDeliveryId(r.get("delivery_id"));
                    e.setMaterialId(r.get("material_id"));
                    e.setSupplierId(r.get("supplier_id"));
                    e.setMaterialName(r.get("material_name"));
                    e.setDepartment(r.get("department"));
                    e.setExpectedDeliveryDate(validation.parseDate(r.get("expected_delivery_date"), fmtExp));
                    e.setActualDeliveryDate(validation.parseDate(r.get("actual_delivery_date"), fmtAct));
                    e.setSupplierStatus(r.get("supplier_status"));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                materialSupplierRepo.deleteAllInBatch();
                materialSupplierRepo.saveAll(list);
                target.setMaterialSupplier(list);
            }
            case "inventory" -> {
                List<InventoryEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    InventoryEntity e = new InventoryEntity();
                    e.setInventoryId(r.get("inventory_id"));
                    e.setMaterialId(r.get("material_id"));
                    e.setMaterialName(r.get("material_name"));
                    e.setDepartment(r.get("department"));
                    e.setAvailableQuantity(parseDouble(r.get("available_quantity")));
                    e.setMinimumStockLevel(parseDouble(r.get("minimum_stock_level")));
                    e.setReservedQuantity(parseDouble(r.get("reserved_quantity")));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                inventoryRepo.deleteAllInBatch();
                inventoryRepo.saveAll(list);
                target.setInventory(list);
            }
            case "quality_inspection" -> {
                DateFormatSpec fmt = validation.detectDateFormat(colVals(rows, "date"));
                List<QualityInspectionEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    QualityInspectionEntity e = new QualityInspectionEntity();
                    e.setInspectionId(r.get("inspection_id"));
                    e.setProductionId(r.get("production_id"));
                    e.setProductionLine(r.get("production_line"));
                    e.setDate(validation.parseDate(r.get("date"), fmt));
                    e.setInspectedUnits(parseInt(r.get("inspected_units")));
                    e.setDefectiveUnits(parseInt(r.get("defective_units")));
                    e.setDefectType(r.get("defect_type"));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                qualityRepo.deleteAllInBatch();
                qualityRepo.saveAll(list);
                target.setQualityInspection(list);
            }
            case "workforce_shifts" -> {
                DateFormatSpec fmt = validation.detectDateFormat(colVals(rows, "date"));
                List<WorkforceShiftEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    WorkforceShiftEntity e = new WorkforceShiftEntity();
                    e.setWorkforceId(r.get("workforce_id"));
                    e.setDate(validation.parseDate(r.get("date"), fmt));
                    e.setDepartment(r.get("department"));
                    e.setShift(r.get("shift"));
                    e.setRequiredWorkers(parseInt(r.get("required_workers")));
                    e.setAvailableWorkers(parseInt(r.get("available_workers")));
                    e.setAbsentWorkers(parseInt(r.get("absent_workers")));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                workforceRepo.deleteAllInBatch();
                workforceRepo.saveAll(list);
                target.setWorkforceShifts(list);
            }
            case "production_orders" -> {
                DateFormatSpec fmtStart = validation.detectDateFormat(colVals(rows, "planned_start_date"));
                DateFormatSpec fmtDel = validation.detectDateFormat(colVals(rows, "planned_delivery_date"));
                List<ProductionOrderEntity> list = new ArrayList<>(rows.size());
                for (var r : rows) {
                    ProductionOrderEntity e = new ProductionOrderEntity();
                    e.setOrderId(r.get("order_id"));
                    e.setCustomer(r.get("customer"));
                    e.setProduct(r.get("product"));
                    e.setQuantity(parseInt(r.get("quantity")));
                    e.setPriority(r.get("priority"));
                    e.setPlannedStartDate(validation.parseDate(r.get("planned_start_date"), fmtStart));
                    e.setPlannedDeliveryDate(validation.parseDate(r.get("planned_delivery_date"), fmtDel));
                    e.setOrderStatus(r.get("order_status"));
                    e.setKeyMaterialId(r.get("key_material_id"));
                    e.setDataSource(r.get("data_source"));
                    list.add(e);
                }
                orderRepo.deleteAllInBatch();
                orderRepo.saveAll(list);
                target.setProductionOrders(list);
            }
        }
    }

    public String installUpload(Path uploadPath, String key) throws IOException {
        Path target = getDataDir().resolve(DataValidationService.SCHEMAS.get(key).filename());
        Path archive = getUploadDir().resolve("archive");
        Files.createDirectories(archive);
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
        String current = getData().getFiles().get(key);
        if (current != null) {
            Path currentPath = getDataDir().resolve(current);
            if (Files.exists(currentPath)) {
                Files.move(currentPath, archive.resolve(stamp + "_" + current), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.copy(uploadPath, target, StandardCopyOption.REPLACE_EXISTING);
        return target.getFileName().toString();
    }

    private List<String> colVals(List<Map<String, String>> rows, String col) {
        return rows.stream().map(r -> r.get(col)).toList();
    }

    private Integer parseInt(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Double parseDouble(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            double v = Double.parseDouble(s.trim());
            return Double.isNaN(v) || Double.isInfinite(v) ? null : v;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
