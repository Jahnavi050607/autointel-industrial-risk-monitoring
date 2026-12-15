# Data notes

## Your file: Factory_Synthetic_Data_FIXED.csv (production log)
750 rows x 12 columns, no missing values, no duplicates. Dates `DD-Mon-YYYY`, 01-Nov-2026 to 30-Dec-2026.
6 departments, 24 lines (4 per department), 5 vehicle models, 3 shifts, 24 supervisors.
`Production_Gap` and `Achievement_Rate` were verified on every row.
The `Remarks` column looks randomly assigned (e.g. "On schedule" rows range from 71% to 111% of plan), so it is
not used as a training label.

## Synthetic datasets (generated, `data_source = synthetic`)
| File | Rows | Linked to your data by |
|---|---|---|
| Machine_Status.csv | 72 (3 per line) | production_line; lines with more "Machine interruption" remarks get worse machine health |
| Maintenance_Records.csv | 288 | machine_id |
| Material_Supplier.csv | 97 deliveries | material_id, department |
| Inventory.csv | 24 materials | material_id |
| Quality_Inspection.csv | 750 (one per production run) | production_id, production_line, date; inspected units = actual units |
| Workforce_Shifts.csv | 1,080 (day x department x shift) | department, shift, date; more absences where "Extra shift required" was logged |
| Production_Orders.csv | 180 | product = vehicle_model; key_material_id = inventory material |

Columns follow the spec, plus a few helpful extras (department, machine_type, maintenance_interval_days,
delivery_id, production_id, date in workforce, key_material_id).

## Models (results on the bundled data)
- **Isolation Forest** (machine temperature, vibration, hours): unsupervised, flags 8 of 72 machines. No accuracy claimed.
- **Random Forest** (run achievement class from pre-run features, time-based split): accuracy 0.38 vs 0.44 baseline,
  so **not better than baseline**. Shown for transparency; rules drive production alerts. Expected, because the
  real production outcomes look random with respect to the available features.
- **XGBoost** (order delay, 5-fold CV): ROC AUC about 0.64, a **weak** signal, trained on **synthetic** labels.
- **Rules**: low inventory, supplier delays, overdue maintenance, temperature/vibration limits, defect rate > 3%,
  staffing < 92%, output < 88% of plan, overdue or unstarted orders.

Upload real files with the same names/columns and the whole pipeline (validation, models, alerts) re-runs.
