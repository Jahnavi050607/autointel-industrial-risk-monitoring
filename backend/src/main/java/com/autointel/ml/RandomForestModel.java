package com.autointel.ml;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

import com.autointel.model.MaintenanceRecordEntity;
import com.autointel.model.ProductionLogEntity;
import com.autointel.model.WorkforceShiftEntity;
import com.autointel.service.DataProcessorService.EnrichedMachine;

@Component
public class RandomForestModel {

    public record LineScore(String productionLine, String department, LocalDate date, double pHigh, double pMedium, double riskScore) {}

    public record Result(Map<String, LineScore> lineScores, Map<String, Object> metadata) {}

    private static class TreeNode {
        int feature = -1;
        double threshold;
        double[] probs;
        TreeNode left;
        TreeNode right;
    }

    private static final String[] CLASSES = {"low", "medium", "high"};

    public Result run(
            List<ProductionLogEntity> prod,
            List<EnrichedMachine> machines,
            List<WorkforceShiftEntity> workforce,
            List<MaintenanceRecordEntity> maintenance) {
        if (prod == null || prod.size() < 60) {
            Map<String, Object> skipped = new LinkedHashMap<>();
            skipped.put("model", "Random Forest");
            skipped.put("status", "skipped");
            skipped.put("reason", "Need at least 60 production records.");
            return new Result(Map.of(), skipped);
        }

        List<ProductionLogEntity> sorted = prod.stream()
                .sorted(Comparator.comparing(ProductionLogEntity::getDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ProductionLogEntity::getProductionId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // Compute achievement rates & lagged rolling mean per line
        int n = sorted.size();
        double[] rates = new double[n];
        double rateSum = 0.0;
        int rateCount = 0;
        for (int i = 0; i < n; i++) {
            ProductionLogEntity p = sorted.get(i);
            double r = p.getAchievementRate() != null ? p.getAchievementRate()
                    : (p.getPlannedUnits() != null && p.getPlannedUnits() > 0 && p.getActualUnits() != null
                    ? (double) p.getActualUnits() / p.getPlannedUnits() : 1.0);
            rates[i] = r;
            rateSum += r;
            rateCount++;
        }
        double meanRate = rateCount > 0 ? rateSum / rateCount : 1.0;

        Map<String, List<Double>> lineHist = new HashMap<>();
        double[] lagged = new double[n];
        for (int i = 0; i < n; i++) {
            String line = sorted.get(i).getProductionLine();
            List<Double> h = lineHist.computeIfAbsent(line, k -> new ArrayList<>());
            if (h.isEmpty()) {
                lagged[i] = meanRate;
            } else {
                int start = Math.max(0, h.size() - 3);
                double sum = 0.0;
                for (int k = start; k < h.size(); k++) sum += h.get(k);
                lagged[i] = sum / (h.size() - start);
            }
            h.add(rates[i]);
        }

        // Line-level machine stats & downtime
        Map<String, Double> lineTemp = new HashMap<>();
        Map<String, Integer> lineTempCount = new HashMap<>();
        Map<String, Double> lineVib = new HashMap<>();
        Map<String, Integer> lineAnomalies = new HashMap<>();
        Map<String, Integer> lineOverdue = new HashMap<>();
        Map<String, String> machineLine = new HashMap<>();
        for (EnrichedMachine m : machines) {
            String line = m.entity.getProductionLine();
            if (m.entity.getMachineId() != null) machineLine.put(m.entity.getMachineId(), line);
            if (m.entity.getTemperature() != null) {
                lineTemp.merge(line, m.entity.getTemperature(), Double::sum);
                lineTempCount.merge(line, 1, Integer::sum);
            }
            if (m.entity.getVibration() != null) {
                lineVib.merge(line, m.entity.getVibration(), Math::max);
            }
            if (m.isAnomaly) lineAnomalies.merge(line, 1, Integer::sum);
            if (m.overdue) lineOverdue.merge(line, 1, Integer::sum);
        }
        Map<String, Double> lineDowntime = new HashMap<>();
        for (MaintenanceRecordEntity mr : maintenance) {
            String line = machineLine.get(mr.getMachineId());
            if (line != null && mr.getDowntimeHours() != null) {
                lineDowntime.merge(line, mr.getDowntimeHours(), Double::sum);
            }
        }
        Map<String, Double> wfAbsence = new HashMap<>();
        for (WorkforceShiftEntity w : workforce) {
            if (w.getDate() != null && w.getDepartment() != null && w.getShift() != null
                    && w.getRequiredWorkers() != null && w.getRequiredWorkers() > 0 && w.getAbsentWorkers() != null) {
                String k = w.getDate() + "|" + w.getDepartment() + "|" + w.getShift();
                wfAbsence.put(k, (double) w.getAbsentWorkers() / w.getRequiredWorkers());
            }
        }

        TreeSet<String> shifts = new TreeSet<>();
        TreeSet<String> depts = new TreeSet<>();
        TreeSet<String> models = new TreeSet<>();
        for (ProductionLogEntity p : sorted) {
            if (p.getShift() != null) shifts.add(p.getShift());
            if (p.getDepartment() != null) depts.add(p.getDepartment());
            if (p.getVehicleModel() != null) models.add(p.getVehicleModel());
        }

        List<String> featureNames = new ArrayList<>(List.of(
                "planned_units", "line_recent_rate", "line_temp", "line_vib",
                "line_anomalies", "line_overdue", "line_downtime", "absent_ratio"
        ));
        for (String s : shifts) featureNames.add("shift_" + s);
        for (String d : depts) featureNames.add("department_" + d);
        for (String m : models) featureNames.add("vehicle_model_" + m);

        int numFeat = featureNames.size();
        double[][] X = new double[n][numFeat];
        int[] y = new int[n];
        Map<String, Integer> classCounts = new LinkedHashMap<>();
        classCounts.put("low", 0);
        classCounts.put("medium", 0);
        classCounts.put("high", 0);

        for (int i = 0; i < n; i++) {
            ProductionLogEntity p = sorted.get(i);
            String lbl = rates[i] < 0.85 ? "high" : (rates[i] < 0.95 ? "medium" : "low");
            y[i] = "low".equals(lbl) ? 0 : ("medium".equals(lbl) ? 1 : 2);
            classCounts.merge(lbl, 1, Integer::sum);

            String line = p.getProductionLine();
            X[i][0] = p.getPlannedUnits() != null ? p.getPlannedUnits() : 0.0;
            X[i][1] = lagged[i];
            X[i][2] = lineTempCount.containsKey(line) ? lineTemp.get(line) / lineTempCount.get(line) : 0.0;
            X[i][3] = lineVib.getOrDefault(line, 0.0);
            X[i][4] = lineAnomalies.getOrDefault(line, 0);
            X[i][5] = lineOverdue.getOrDefault(line, 0);
            X[i][6] = lineDowntime.getOrDefault(line, 0.0);
            X[i][7] = wfAbsence.getOrDefault(p.getDate() + "|" + p.getDepartment() + "|" + p.getShift(), 0.0);

            int idx = 8;
            for (String s : shifts) X[i][idx++] = s.equals(p.getShift()) ? 1.0 : 0.0;
            for (String d : depts) X[i][idx++] = d.equals(p.getDepartment()) ? 1.0 : 0.0;
            for (String m : models) X[i][idx++] = m.equals(p.getVehicleModel()) ? 1.0 : 0.0;
        }

        // Time-based 80/20 split
        LocalDate[] dates = sorted.stream().map(ProductionLogEntity::getDate).sorted().toArray(LocalDate[]::new);
        LocalDate cut = dates[(int) Math.floor(0.8 * (dates.length - 1))];
        List<Integer> trainIdx = new ArrayList<>();
        List<Integer> testIdx = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (sorted.get(i).getDate() != null && !sorted.get(i).getDate().isAfter(cut)) trainIdx.add(i);
            else testIdx.add(i);
        }
        if (testIdx.size() < 20) {
            trainIdx.clear();
            testIdx.clear();
            int split = (int) (n * 0.8);
            for (int i = 0; i < n; i++) {
                if (i < split) trainIdx.add(i);
                else testIdx.add(i);
            }
        }

        double[][] Xtrain = new double[trainIdx.size()][];
        int[] yTrain = new int[trainIdx.size()];
        for (int i = 0; i < trainIdx.size(); i++) {
            Xtrain[i] = X[trainIdx.get(i)];
            yTrain[i] = y[trainIdx.get(i)];
        }
        double[][] Xtest = new double[testIdx.size()][];
        int[] yTest = new int[testIdx.size()];
        for (int i = 0; i < testIdx.size(); i++) {
            Xtest[i] = X[testIdx.get(i)];
            yTest[i] = y[testIdx.get(i)];
        }

        double[] featImp = new double[numFeat];
        List<TreeNode> evalForest = fitForest(Xtrain, yTrain, 120, 8, 3, new double[numFeat], new Random(42L));
        int[] yPred = predict(evalForest, Xtest);
        int majority = majorityClass(yTrain);
        int[] baseline = new int[yTest.length];
        Arrays.fill(baseline, majority);

        Map<String, Object> metrics = ModelEvaluation.classificationReport(yTest, yPred, baseline, null, 3);

        // Refit on all data for current scoring
        List<TreeNode> fullForest = fitForest(X, y, 120, 8, 3, featImp, new Random(42L));
        double[][] proba = predictProba(fullForest, X);

        Map<String, LineScore> latestScores = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            ProductionLogEntity p = sorted.get(i);
            double pMed = proba[i][1];
            double pHigh = proba[i][2];
            double score = Math.round((pHigh + 0.5 * pMed) * 1000.0) / 10.0;
            latestScores.put(p.getProductionLine(),
                    new LineScore(p.getProductionLine(), p.getDepartment(), p.getDate(), pHigh, pMed, score));
        }

        double impSum = Arrays.stream(featImp).sum();
        List<Map<String, Object>> topFeatures = new ArrayList<>();
        Integer[] order = new Integer[numFeat];
        for (int i = 0; i < numFeat; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Double.compare(featImp[b], featImp[a]));
        for (int k = 0; k < Math.min(6, numFeat); k++) {
            int fIdx = order[k];
            double val = impSum > 0 ? featImp[fIdx] / impSum : 0.0;
            topFeatures.add(Map.of("feature", featureNames.get(fIdx), "importance", ModelEvaluation.round3(val)));
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("model", "Random Forest");
        meta.put("status", "trained");
        meta.put("type", "supervised (labels from measured achievement rate)");
        meta.put("target", "Run achievement class: high < 85%, medium 85-95%, low >= 95%");
        meta.put("train_rows", trainIdx.size());
        meta.put("test_rows", testIdx.size());
        meta.put("split", "time-based (later dates held out)");
        meta.put("class_counts", classCounts);
        meta.put("metrics", metrics);
        meta.put("verdict_text", ModelEvaluation.VERDICT_TEXT.get(metrics.get("verdict")));
        meta.put("top_features", topFeatures);
        return new Result(latestScores, meta);
    }

    private List<TreeNode> fitForest(double[][] X, int[] y, int nTrees, int maxDepth, int minLeaf,
            double[] featImp, Random rng) {
        int n = X.length;
        int d = X[0].length;
        int mtry = Math.max(1, (int) Math.sqrt(d));

        // Balanced class weights
        int[] counts = new int[3];
        for (int c : y) counts[c]++;
        double[] weights = new double[3];
        for (int c = 0; c < 3; c++) {
            weights[c] = counts[c] > 0 ? (double) n / (3.0 * counts[c]) : 1.0;
        }

        List<TreeNode> forest = new ArrayList<>(nTrees);
        for (int t = 0; t < nTrees; t++) {
            int[] sample = new int[n];
            for (int i = 0; i < n; i++) sample[i] = rng.nextInt(n);
            forest.add(buildTree(X, y, weights, sample, 0, maxDepth, minLeaf, mtry, featImp, rng));
        }
        return forest;
    }

    private TreeNode buildTree(double[][] X, int[] y, double[] weights, int[] idx,
            int depth, int maxDepth, int minLeaf, int mtry, double[] featImp, Random rng) {
        TreeNode node = new TreeNode();
        double[] classW = new double[3];
        double totalW = 0.0;
        for (int i : idx) {
            double w = weights[y[i]];
            classW[y[i]] += w;
            totalW += w;
        }
        node.probs = new double[3];
        if (totalW > 0) {
            for (int c = 0; c < 3; c++) node.probs[c] = classW[c] / totalW;
        }

        double parentGini = gini(classW, totalW);
        if (depth >= maxDepth || idx.length < 2 * minLeaf || parentGini < 1e-7) {
            return node;
        }

        int d = X[0].length;
        int[] featPool = new int[d];
        for (int i = 0; i < d; i++) featPool[i] = i;
        for (int i = d - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int tmp = featPool[i];
            featPool[i] = featPool[j];
            featPool[j] = tmp;
        }

        int bestFeat = -1;
        double bestThresh = 0.0;
        double bestGain = 0.0;

        for (int f = 0; f < mtry; f++) {
            int feat = featPool[f];
            Integer[] sorted = new Integer[idx.length];
            for (int i = 0; i < idx.length; i++) sorted[i] = idx[i];
            Arrays.sort(sorted, Comparator.comparingDouble(a -> X[a][feat]));

            double[] leftW = new double[3];
            double[] rightW = Arrays.copyOf(classW, 3);
            double leftTotal = 0.0;
            double rightTotal = totalW;

            for (int i = 0; i < sorted.length - 1; i++) {
                int rowIdx = sorted[i];
                int cls = y[rowIdx];
                double w = weights[cls];
                leftW[cls] += w;
                rightW[cls] -= w;
                leftTotal += w;
                rightTotal -= w;

                if (i + 1 < minLeaf || sorted.length - 1 - i < minLeaf) continue;
                double v1 = X[rowIdx][feat];
                double v2 = X[sorted[i + 1]][feat];
                if (Double.compare(v1, v2) == 0) continue;

                double gLeft = gini(leftW, leftTotal);
                double gRight = gini(rightW, rightTotal);
                double gain = parentGini - (leftTotal / totalW) * gLeft - (rightTotal / totalW) * gRight;
                if (gain > bestGain) {
                    bestGain = gain;
                    bestFeat = feat;
                    bestThresh = 0.5 * (v1 + v2);
                }
            }
        }

        if (bestFeat == -1) {
            return node;
        }

        featImp[bestFeat] += bestGain * totalW;
        List<Integer> leftList = new ArrayList<>();
        List<Integer> rightList = new ArrayList<>();
        for (int i : idx) {
            if (X[i][bestFeat] <= bestThresh) leftList.add(i);
            else rightList.add(i);
        }

        node.feature = bestFeat;
        node.threshold = bestThresh;
        node.left = buildTree(X, y, weights, leftList.stream().mapToInt(Integer::intValue).toArray(),
                depth + 1, maxDepth, minLeaf, mtry, featImp, rng);
        node.right = buildTree(X, y, weights, rightList.stream().mapToInt(Integer::intValue).toArray(),
                depth + 1, maxDepth, minLeaf, mtry, featImp, rng);
        return node;
    }

    private double gini(double[] classW, double totalW) {
        if (totalW <= 0) return 0.0;
        double sumSq = 0.0;
        for (double w : classW) {
            double p = w / totalW;
            sumSq += p * p;
        }
        return 1.0 - sumSq;
    }

    private double[][] predictProba(List<TreeNode> forest, double[][] X) {
        double[][] out = new double[X.length][3];
        for (int i = 0; i < X.length; i++) {
            for (TreeNode t : forest) {
                double[] p = evalTree(t, X[i]);
                for (int c = 0; c < 3; c++) out[i][c] += p[c];
            }
            for (int c = 0; c < 3; c++) out[i][c] /= forest.size();
        }
        return out;
    }

    private int[] predict(List<TreeNode> forest, double[][] X) {
        double[][] proba = predictProba(forest, X);
        int[] pred = new int[X.length];
        for (int i = 0; i < X.length; i++) {
            int best = 0;
            if (proba[i][1] > proba[i][best]) best = 1;
            if (proba[i][2] > proba[i][best]) best = 2;
            pred[i] = best;
        }
        return pred;
    }

    private double[] evalTree(TreeNode node, double[] x) {
        if (node.feature == -1 || node.left == null || node.right == null) {
            return node.probs;
        }
        return x[node.feature] <= node.threshold ? evalTree(node.left, x) : evalTree(node.right, x);
    }

    private int majorityClass(int[] y) {
        int[] c = new int[3];
        for (int v : y) c[v]++;
        int best = 0;
        if (c[1] > c[best]) best = 1;
        if (c[2] > c[best]) best = 2;
        return best;
    }
}
