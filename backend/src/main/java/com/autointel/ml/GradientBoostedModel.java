package com.autointel.ml;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.autointel.model.InventoryEntity;
import com.autointel.model.MaterialSupplierEntity;
import com.autointel.model.ProductionOrderEntity;
import com.autointel.model.WorkforceShiftEntity;

@Component
public class GradientBoostedModel {

    private static final List<String> FEATURES = List.of(
            "quantity", "lead_days", "priority_level", "stock_cover",
            "supplier_delay_share", "pending_overdue", "assembly_absence"
    );

    public record Result(Map<String, Double> delayProbabilities, Map<String, Object> metadata) {}

    private static class RegNode {
        int feature = -1;
        double threshold;
        double value;
        RegNode left;
        RegNode right;
    }

    private static class GbmModel {
        double baseScore;
        double learningRate;
        List<RegNode> trees = new ArrayList<>();
    }

    public Result run(
            List<ProductionOrderEntity> orders,
            List<InventoryEntity> inventory,
            List<MaterialSupplierEntity> deliveries,
            List<WorkforceShiftEntity> workforce,
            LocalDate ref) {
        if (orders == null || orders.isEmpty()) {
            Map<String, Object> skipped = new LinkedHashMap<>();
            skipped.put("model", "XGBoost");
            skipped.put("status", "skipped");
            skipped.put("reason", "No production orders loaded.");
            return new Result(Map.of(), skipped);
        }

        int n = orders.size();
        Map<String, Double> stockCoverMap = new HashMap<>();
        for (InventoryEntity inv : inventory) {
            if (inv.getMaterialId() != null && inv.getAvailableQuantity() != null
                    && inv.getReservedQuantity() != null && inv.getMinimumStockLevel() != null
                    && inv.getMinimumStockLevel() > 0) {
                stockCoverMap.put(inv.getMaterialId(),
                        (inv.getAvailableQuantity() - inv.getReservedQuantity()) / inv.getMinimumStockLevel());
            }
        }

        Map<String, List<MaterialSupplierEntity>> matDeliveries = new HashMap<>();
        for (MaterialSupplierEntity d : deliveries) {
            if (d.getMaterialId() != null) {
                matDeliveries.computeIfAbsent(d.getMaterialId(), k -> new ArrayList<>()).add(d);
            }
        }
        Map<String, Double> delayShareMap = new HashMap<>();
        Map<String, Double> overdueMap = new HashMap<>();
        for (var e : matDeliveries.entrySet()) {
            List<MaterialSupplierEntity> list = e.getValue();
            long late = list.stream().filter(d -> "delayed".equalsIgnoreCase(d.getSupplierStatus())).count();
            long overdue = list.stream().filter(d -> d.getActualDeliveryDate() == null
                    && d.getExpectedDeliveryDate() != null && d.getExpectedDeliveryDate().isBefore(ref)).count();
            delayShareMap.put(e.getKey(), (double) late / list.size());
            overdueMap.put(e.getKey(), (double) overdue);
        }

        double assemblyAbsence = 0.0;
        long reqSum = 0, absSum = 0;
        for (WorkforceShiftEntity w : workforce) {
            if (w.getDepartment() != null && w.getDepartment().toLowerCase().contains("final")) {
                if (w.getRequiredWorkers() != null) reqSum += w.getRequiredWorkers();
                if (w.getAbsentWorkers() != null) absSum += w.getAbsentWorkers();
            }
        }
        if (reqSum > 0) assemblyAbsence = (double) absSum / reqSum;

        int numFeat = FEATURES.size();
        Double[][] rawX = new Double[n][numFeat];
        List<Integer> closedIdx = new ArrayList<>();
        List<Integer> closedLabels = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            ProductionOrderEntity o = orders.get(i);
            rawX[i][0] = o.getQuantity() != null ? o.getQuantity().doubleValue() : null;
            rawX[i][1] = (o.getPlannedStartDate() != null && o.getPlannedDeliveryDate() != null)
                    ? (double) ChronoUnit.DAYS.between(o.getPlannedStartDate(), o.getPlannedDeliveryDate()) : null;
            rawX[i][2] = (double) priorityLevel(o.getPriority());
            String mat = o.getKeyMaterialId();
            rawX[i][3] = mat != null ? stockCoverMap.get(mat) : null;
            rawX[i][4] = mat != null ? delayShareMap.get(mat) : null;
            rawX[i][5] = mat != null ? overdueMap.get(mat) : null;
            rawX[i][6] = assemblyAbsence;

            String st = o.getOrderStatus() != null ? o.getOrderStatus().toLowerCase() : "";
            if ("completed".equals(st) || "delayed".equals(st)) {
                closedIdx.add(i);
                closedLabels.add("delayed".equals(st) ? 1 : 0);
            }
        }

        // Median imputation
        double[][] X = new double[n][numFeat];
        for (int j = 0; j < numFeat; j++) {
            List<Double> vals = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (rawX[i][j] != null) vals.add(rawX[i][j]);
            }
            Collections.sort(vals);
            double med = vals.isEmpty() ? 0.0 : vals.get(vals.size() / 2);
            for (int i = 0; i < n; i++) {
                X[i][j] = rawX[i][j] != null ? rawX[i][j] : med;
            }
        }

        long positives = closedLabels.stream().filter(v -> v == 1).count();
        if (closedIdx.size() < 40 || positives < 5) {
            Map<String, Object> skipped = new LinkedHashMap<>();
            skipped.put("model", "XGBoost");
            skipped.put("status", "skipped");
            skipped.put("reason", "Need at least 40 finished orders including 5 delayed.");
            return new Result(Map.of(), skipped);
        }

        int m = closedIdx.size();
        double[][] Xclosed = new double[m][];
        int[] yClosed = new int[m];
        for (int i = 0; i < m; i++) {
            Xclosed[i] = X[closedIdx.get(i)];
            yClosed[i] = closedLabels.get(i);
        }

        // 5-fold stratified CV
        int[] folds = stratifiedFolds(yClosed, 5, new Random(42L));
        double[] probaCv = new double[m];
        int[] predCv = new int[m];
        for (int f = 0; f < 5; f++) {
            List<Integer> tr = new ArrayList<>();
            List<Integer> va = new ArrayList<>();
            for (int i = 0; i < m; i++) {
                if (folds[i] == f) va.add(i);
                else tr.add(i);
            }
            double[][] Xtr = new double[tr.size()][];
            int[] ytr = new int[tr.size()];
            for (int i = 0; i < tr.size(); i++) {
                Xtr[i] = Xclosed[tr.get(i)];
                ytr[i] = yClosed[tr.get(i)];
            }
            GbmModel foldModel = fitGbm(Xtr, ytr, 150, 3, 0.08, 0.9, new double[numFeat], new Random(42L + f));
            for (int idx : va) {
                double p = predictOne(foldModel, Xclosed[idx]);
                probaCv[idx] = p;
                predCv[idx] = p >= 0.5 ? 1 : 0;
            }
        }

        int[] baseline = new int[m];
        Map<String, Object> metrics = ModelEvaluation.classificationReport(yClosed, predCv, baseline, probaCv, 2);

        double[] featImp = new double[numFeat];
        GbmModel fullModel = fitGbm(Xclosed, yClosed, 150, 3, 0.08, 0.9, featImp, new Random(42L));

        Map<String, Double> outProba = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            double p = predictOne(fullModel, X[i]);
            outProba.put(orders.get(i).getOrderId(), ModelEvaluation.round3(p));
        }
        // Out-of-fold probabilities for closed orders
        for (int i = 0; i < m; i++) {
            String oid = orders.get(closedIdx.get(i)).getOrderId();
            outProba.put(oid, ModelEvaluation.round3(probaCv[i]));
        }

        double impSum = Arrays.stream(featImp).sum();
        Integer[] order = new Integer[numFeat];
        for (int i = 0; i < numFeat; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Double.compare(featImp[b], featImp[a]));
        List<Map<String, Object>> impList = new ArrayList<>();
        for (int idx : order) {
            double val = impSum > 0 ? featImp[idx] / impSum : 0.0;
            impList.add(Map.of("feature", FEATURES.get(idx), "importance", ModelEvaluation.round3(val)));
        }

        boolean synthetic = orders.stream().anyMatch(o -> "synthetic".equalsIgnoreCase(o.getDataSource()));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("model", "XGBoost");
        meta.put("status", "trained");
        meta.put("type", "supervised (order_status labels)");
        meta.put("target", "Order delivered late (Delayed vs Completed)");
        meta.put("train_rows", m);
        meta.put("positives", (int) positives);
        meta.put("split", "5-fold stratified cross-validation");
        meta.put("metrics", metrics);
        meta.put("verdict_text", ModelEvaluation.VERDICT_TEXT.get(metrics.get("verdict")));
        meta.put("synthetic_labels", synthetic);
        meta.put("features", FEATURES);
        meta.put("importance", impList);
        return new Result(outProba, meta);
    }

    private int priorityLevel(String p) {
        if (p == null) return 1;
        return switch (p.toLowerCase()) {
            case "low" -> 0;
            case "high" -> 2;
            case "critical" -> 3;
            default -> 1;
        };
    }

    private int[] stratifiedFolds(int[] y, int k, Random rng) {
        List<Integer> pos = new ArrayList<>();
        List<Integer> neg = new ArrayList<>();
        for (int i = 0; i < y.length; i++) {
            if (y[i] == 1) pos.add(i);
            else neg.add(i);
        }
        Collections.shuffle(pos, rng);
        Collections.shuffle(neg, rng);
        int[] folds = new int[y.length];
        for (int i = 0; i < pos.size(); i++) folds[pos.get(i)] = i % k;
        for (int i = 0; i < neg.size(); i++) folds[neg.get(i)] = i % k;
        return folds;
    }

    private GbmModel fitGbm(double[][] X, int[] y, int nEstimators, int maxDepth, double lr, double subsample,
            double[] featImp, Random rng) {
        int n = X.length;
        double posRate = 0.0;
        for (int v : y) posRate += v;
        posRate /= n;
        posRate = Math.max(1e-5, Math.min(1 - 1e-5, posRate));

        GbmModel model = new GbmModel();
        model.baseScore = Math.log(posRate / (1.0 - posRate));
        model.learningRate = lr;

        double[] rawPred = new double[n];
        Arrays.fill(rawPred, model.baseScore);

        for (int t = 0; t < nEstimators; t++) {
            double[] grad = new double[n];
            double[] hess = new double[n];
            for (int i = 0; i < n; i++) {
                double p = sigmoid(rawPred[i]);
                grad[i] = p - y[i]; // derivative of log-loss wrt raw score
                hess[i] = Math.max(1e-6, p * (1.0 - p));
            }

            List<Integer> sub = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (rng.nextDouble() <= subsample) sub.add(i);
            }
            if (sub.isEmpty()) sub.add(0);

            int[] idx = sub.stream().mapToInt(Integer::intValue).toArray();
            RegNode tree = buildRegTree(X, grad, hess, idx, 0, maxDepth, featImp);
            model.trees.add(tree);

            for (int i = 0; i < n; i++) {
                rawPred[i] += lr * evalRegTree(tree, X[i]);
            }
        }
        return model;
    }

    private RegNode buildRegTree(double[][] X, double[] grad, double[] hess, int[] idx,
            int depth, int maxDepth, double[] featImp) {
        RegNode node = new RegNode();
        double sumG = 0.0, sumH = 0.0;
        for (int i : idx) {
            sumG += grad[i];
            sumH += hess[i];
        }
        double lambda = 1.0;
        node.value = -sumG / (sumH + lambda);

        if (depth >= maxDepth || idx.length < 6) {
            return node;
        }

        double parentScore = (sumG * sumG) / (sumH + lambda);
        int d = X[0].length;
        int bestFeat = -1;
        double bestThresh = 0.0;
        double bestGain = 0.0;

        for (int feat = 0; feat < d; feat++) {
            int f = feat;
            Integer[] sorted = new Integer[idx.length];
            for (int i = 0; i < idx.length; i++) sorted[i] = idx[i];
            Arrays.sort(sorted, Comparator.comparingDouble(a -> X[a][f]));

            double gL = 0.0, hL = 0.0;
            for (int i = 0; i < sorted.length - 1; i++) {
                int r = sorted[i];
                gL += grad[r];
                hL += hess[r];
                if (i + 1 < 2 || sorted.length - 1 - i < 2) continue;
                double v1 = X[r][f];
                double v2 = X[sorted[i + 1]][f];
                if (Double.compare(v1, v2) == 0) continue;

                double gR = sumG - gL;
                double hR = sumH - hL;
                double gain = 0.5 * ((gL * gL) / (hL + lambda) + (gR * gR) / (hR + lambda) - parentScore);
                if (gain > bestGain) {
                    bestGain = gain;
                    bestFeat = f;
                    bestThresh = 0.5 * (v1 + v2);
                }
            }
        }

        if (bestFeat == -1 || bestGain <= 1e-6) {
            return node;
        }

        featImp[bestFeat] += bestGain;
        List<Integer> leftList = new ArrayList<>();
        List<Integer> rightList = new ArrayList<>();
        for (int i : idx) {
            if (X[i][bestFeat] <= bestThresh) leftList.add(i);
            else rightList.add(i);
        }

        node.feature = bestFeat;
        node.threshold = bestThresh;
        node.left = buildRegTree(X, grad, hess, leftList.stream().mapToInt(Integer::intValue).toArray(), depth + 1, maxDepth, featImp);
        node.right = buildRegTree(X, grad, hess, rightList.stream().mapToInt(Integer::intValue).toArray(), depth + 1, maxDepth, featImp);
        return node;
    }

    private double evalRegTree(RegNode node, double[] x) {
        if (node.feature == -1 || node.left == null || node.right == null) {
            return node.value;
        }
        return x[node.feature] <= node.threshold ? evalRegTree(node.left, x) : evalRegTree(node.right, x);
    }

    private double predictOne(GbmModel model, double[] x) {
        double raw = model.baseScore;
        for (RegNode t : model.trees) {
            raw += model.learningRate * evalRegTree(t, x);
        }
        return sigmoid(raw);
    }

    private double sigmoid(double z) {
        if (z > 30) return 1.0;
        if (z < -30) return 0.0;
        return 1.0 / (1.0 + Math.exp(-z));
    }
}
