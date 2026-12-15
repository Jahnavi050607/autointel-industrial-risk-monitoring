package com.autointel.model;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "quality_inspection")
public class QualityInspectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inspection_id", length = 60)
    private String inspectionId;

    @Column(name = "production_id", length = 60)
    private String productionId;

    @Column(name = "production_line", length = 60)
    private String productionLine;

    @Column(name = "inspection_date")
    private LocalDate date;

    @Column(name = "inspected_units")
    private Integer inspectedUnits;

    @Column(name = "defective_units")
    private Integer defectiveUnits;

    @Column(name = "defect_type", length = 100)
    private String defectType;

    @Column(name = "data_source", length = 40)
    private String dataSource;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getInspectionId() { return inspectionId; }
    public void setInspectionId(String inspectionId) { this.inspectionId = inspectionId; }

    public String getProductionId() { return productionId; }
    public void setProductionId(String productionId) { this.productionId = productionId; }

    public String getProductionLine() { return productionLine; }
    public void setProductionLine(String productionLine) { this.productionLine = productionLine; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public Integer getInspectedUnits() { return inspectedUnits; }
    public void setInspectedUnits(Integer inspectedUnits) { this.inspectedUnits = inspectedUnits; }

    public Integer getDefectiveUnits() { return defectiveUnits; }
    public void setDefectiveUnits(Integer defectiveUnits) { this.defectiveUnits = defectiveUnits; }

    public String getDefectType() { return defectType; }
    public void setDefectType(String defectType) { this.defectType = defectType; }

    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
}
