package com.autointel.model;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "workforce_shifts")
public class WorkforceShiftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workforce_id", length = 60)
    private String workforceId;

    @Column(name = "shift_date")
    private LocalDate date;

    @Column(length = 80)
    private String department;

    @Column(length = 40)
    private String shift;

    @Column(name = "required_workers")
    private Integer requiredWorkers;

    @Column(name = "available_workers")
    private Integer availableWorkers;

    @Column(name = "absent_workers")
    private Integer absentWorkers;

    @Column(name = "data_source", length = 40)
    private String dataSource;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getWorkforceId() { return workforceId; }
    public void setWorkforceId(String workforceId) { this.workforceId = workforceId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getShift() { return shift; }
    public void setShift(String shift) { this.shift = shift; }

    public Integer getRequiredWorkers() { return requiredWorkers; }
    public void setRequiredWorkers(Integer requiredWorkers) { this.requiredWorkers = requiredWorkers; }

    public Integer getAvailableWorkers() { return availableWorkers; }
    public void setAvailableWorkers(Integer availableWorkers) { this.availableWorkers = availableWorkers; }

    public Integer getAbsentWorkers() { return absentWorkers; }
    public void setAbsentWorkers(Integer absentWorkers) { this.absentWorkers = absentWorkers; }

    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
}
