package com.autointel.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.autointel.model.InventoryEntity;
import com.autointel.model.MachineStatusEntity;
import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.MaterialSupplierEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.ProductionOrderEntity;
import com.autointel.model.QualityInspectionEntity;
import com.autointel.model.WorkforceShiftEntity;

public class FactoryData {
    private List<ProductionLogEntity> productionLogs = List.of();
    private List<MachineStatusEntity> machineStatus = List.of();
    private List<MaintenanceRecordEntity> maintenanceRecords = List.of();
    private List<MaterialSupplierEntity> materialSupplier = List.of();
    private List<InventoryEntity> inventory = List.of();
    private List<QualityInspectionEntity> qualityInspection = List.of();
    private List<WorkforceShiftEntity> workforceShifts = List.of();
    private List<ProductionOrderEntity> productionOrders = List.of();

    private final Map<String, Map<String, Object>> reports = new LinkedHashMap<>();
    private final Map<String, String> files = new LinkedHashMap<>();
    private List<Map<String, Object>> unmatched = new ArrayList<>();
    private Instant loadedAt;

    public List<ProductionLogEntity> getProductionLogs() { return productionLogs; }
    public void setProductionLogs(List<ProductionLogEntity> productionLogs) { this.productionLogs = productionLogs; }

    public List<MachineStatusEntity> getMachineStatus() { return machineStatus; }
    public void setMachineStatus(List<MachineStatusEntity> machineStatus) { this.machineStatus = machineStatus; }

    public List<MaintenanceRecordEntity> getMaintenanceRecords() { return maintenanceRecords; }
    public void setMaintenanceRecords(List<MaintenanceRecordEntity> maintenanceRecords) { this.maintenanceRecords = maintenanceRecords; }

    public List<MaterialSupplierEntity> getMaterialSupplier() { return materialSupplier; }
    public void setMaterialSupplier(List<MaterialSupplierEntity> materialSupplier) { this.materialSupplier = materialSupplier; }

    public List<InventoryEntity> getInventory() { return inventory; }
    public void setInventory(List<InventoryEntity> inventory) { this.inventory = inventory; }

    public List<QualityInspectionEntity> getQualityInspection() { return qualityInspection; }
    public void setQualityInspection(List<QualityInspectionEntity> qualityInspection) { this.qualityInspection = qualityInspection; }

    public List<WorkforceShiftEntity> getWorkforceShifts() { return workforceShifts; }
    public void setWorkforceShifts(List<WorkforceShiftEntity> workforceShifts) { this.workforceShifts = workforceShifts; }

    public List<ProductionOrderEntity> getProductionOrders() { return productionOrders; }
    public void setProductionOrders(List<ProductionOrderEntity> productionOrders) { this.productionOrders = productionOrders; }

    public Map<String, Map<String, Object>> getReports() { return reports; }
    public Map<String, String> getFiles() { return files; }

    public List<Map<String, Object>> getUnmatched() { return unmatched; }
    public void setUnmatched(List<Map<String, Object>> unmatched) { this.unmatched = unmatched; }

    public Instant getLoadedAt() { return loadedAt; }
    public void setLoadedAt(Instant loadedAt) { this.loadedAt = loadedAt; }

    public boolean has(String key) {
        return switch (key) {
            case "production_logs" -> !productionLogs.isEmpty();
            case "machine_status" -> !machineStatus.isEmpty();
            case "maintenance_records" -> !maintenanceRecords.isEmpty();
            case "material_supplier" -> !materialSupplier.isEmpty();
            case "inventory" -> !inventory.isEmpty();
            case "quality_inspection" -> !qualityInspection.isEmpty();
            case "workforce_shifts" -> !workforceShifts.isEmpty();
            case "production_orders" -> !productionOrders.isEmpty();
            default -> false;
        };
    }
}
