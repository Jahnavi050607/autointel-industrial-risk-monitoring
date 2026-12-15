package com.autointel.model;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "production_logs")
public class ProductionLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "production_id", length = 60)
    private String productionId;

    @Column(name = "log_date")
    private LocalDate date;

    @Column(name = "production_line", length = 60)
    private String productionLine;

    @Column(name = "planned_units")
    private Integer plannedUnits;

    @Column(name = "actual_units")
    private Integer actualUnits;

    @Column(length = 40)
    private String shift;

    @Column(length = 80)
    private String department;

    @Column(name = "vehicle_model", length = 80)
    private String vehicleModel;

    @Column(name = "production_gap")
    private Integer productionGap;

    @Column(name = "achievement_rate")
    private Double achievementRate;

    @Column(length = 120)
    private String supervisor;

    @Column(length = 160)
    private String remarks;

    @Column(name = "data_source", length = 40)
    private String dataSource;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getProductionId() { return productionId; }
    public void setProductionId(String productionId) { this.productionId = productionId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getProductionLine() { return productionLine; }
    public void setProductionLine(String productionLine) { this.productionLine = productionLine; }

    public Integer getPlannedUnits() { return plannedUnits; }
    public void setPlannedUnits(Integer plannedUnits) { this.plannedUnits = plannedUnits; }

    public Integer getActualUnits() { return actualUnits; }
    public void setActualUnits(Integer actualUnits) { this.actualUnits = actualUnits; }

    public String getShift() { return shift; }
    public void setShift(String shift) { this.shift = shift; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getVehicleModel() { return vehicleModel; }
    public void setVehicleModel(String vehicleModel) { this.vehicleModel = vehicleModel; }

    public Integer getProductionGap() { return productionGap; }
    public void setProductionGap(Integer productionGap) { this.productionGap = productionGap; }

    public Double getAchievementRate() { return achievementRate; }
    public void setAchievementRate(Double achievementRate) { this.achievementRate = achievementRate; }

    public String getSupervisor() { return supervisor; }
    public void setSupervisor(String supervisor) { this.supervisor = supervisor; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
}
