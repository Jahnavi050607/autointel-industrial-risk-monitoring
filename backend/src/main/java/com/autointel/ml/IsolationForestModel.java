package com.autointel.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.autointel.service.DataProcessorService.EnrichedMachine;

@Component
public class IsolationForestModel {

    private static final List<String> FEATURES = List.of("temperature", "vibration", "operating_hours");

    private static class ITreeNode {
        int feature = -1;
        double split = 0.0;
        int size = 0;
        ITreeNode left;
        ITreeNode right;
    }

    public Map<String, Object> run(List<EnrichedMachine> machines, double contamination) {
        List<EnrichedMachine> usable = new ArrayList<>();
        for (EnrichedMachine m : machines) {
            if (m.entity.getTemperature() != null
                    && m.entity.getVibration() != null
                    && m.entity.getOperatingHours() != null) {
                usable.add(m);
            } else {
                m.anomalyScore = null;
                m.isAnomaly = false;
            }
        }
        if (usable.size() < 10) {
            for (EnrichedMachine m : machines) {
                m.anomalyScore = null;
                m.isAnomaly = false;
            }
            Map<String, Object> skipped = new LinkedHashMap<>();
            skipped.put("model", "Isolation Forest");
            skipped.put("status", "skipped");
            skipped.put("reason", "Fewer than 10 machines with complete readings.");
            return skipped;
        }

        int n = usable.size();
        int d = 3;
        double[][] X = new double[n][d];
        for (int i = 0; i < n; i++) {
            var e = usable.get(i).entity;
            X[i][0] = e.getTemperature();
            X[i][1] = e.getVibration();
            X[i][2] = e.getOperatingHours();
        }
        standardize(X);

        int nTrees = 300;
        int sampleSize = Math.min(256, n);
        int maxDepth = (int) Math.ceil(Math.log(sampleSize) / Math.log(2));
        Random rng = new Random(42L);
        List<ITreeNode> forest = new ArrayList<>(nTrees);

        for (int t = 0; t < nTrees; t++) {
            double[][] sub = subsample(X, sampleSize, rng);
            forest.add(buildTree(sub, 0, maxDepth, rng));
        }

        double cN = cFactor(sampleSize);
        double[] raw = new double[n];
        double minRaw = Double.MAX_VALUE;
        double maxRaw = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double avgDepth = 0.0;
            for (ITreeNode tree : forest) {
                avgDepth += pathLength(X[i], tree, 0);
            }
            avgDepth /= nTrees;
            // Higher score = more abnormal
            double s = Math.pow(2.0, -avgDepth / cN);
            raw[i] = s;
            if (s < minRaw) minRaw = s;
            if (s > maxRaw) maxRaw = s;
        }

        double[] sorted = Arrays.copyOf(raw, n);
        Arrays.sort(sorted);
        int cutoffIdx = Math.max(0, Math.min(n - 1, (int) Math.floor((1.0 - contamination) * n)));
        double threshold = sorted[cutoffIdx];

        int flagged = 0;
        for (int i = 0; i < n; i++) {
            double norm = (raw[i] - minRaw) / (maxRaw - minRaw + 1e-9) * 100.0;
            EnrichedMachine m = usable.get(i);
            m.anomalyScore = Math.round(norm * 10.0) / 10.0;
            m.isAnomaly = raw[i] >= threshold;
            if (m.isAnomaly) flagged++;
        }

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("model", "Isolation Forest");
        meta.put("status", "trained");
        meta.put("type", "unsupervised");
        meta.put("features", FEATURES);
        meta.put("machines", n);
        meta.put("flagged", flagged);
        meta.put("contamination", contamination);
        meta.put("note", "Unsupervised: flags machines whose readings differ most from the rest. There are no failure labels, so no accuracy is claimed.");
        return meta;
    }

    private void standardize(double[][] X) {
        int n = X.length;
        int d = X[0].length;
        for (int j = 0; j < d; j++) {
            double mean = 0.0;
            for (double[] row : X) mean += row[j];
            mean /= n;
            double var = 0.0;
            for (double[] row : X) var += (row[j] - mean) * (row[j] - mean);
            double std = Math.sqrt(var / n);
            if (std < 1e-9) std = 1.0;
            for (double[] row : X) row[j] = (row[j] - mean) / std;
        }
    }

    private double[][] subsample(double[][] X, int sampleSize, Random rng) {
        int n = X.length;
        int[] idx = new int[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int tmp = idx[i];
            idx[i] = idx[j];
            idx[j] = tmp;
        }
        double[][] sub = new double[sampleSize][];
        for (int i = 0; i < sampleSize; i++) sub[i] = X[idx[i]];
        return sub;
    }

    private ITreeNode buildTree(double[][] data, int depth, int maxDepth, Random rng) {
        ITreeNode node = new ITreeNode();
        node.size = data.length;
        if (depth >= maxDepth || data.length <= 1) {
            return node;
        }
        int d = data[0].length;
        int feat = rng.nextInt(d);
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double[] row : data) {
            if (row[feat] < min) min = row[feat];
            if (row[feat] > max) max = row[feat];
        }
        if (max - min < 1e-12) {
            return node;
        }
        double split = min + rng.nextDouble() * (max - min);
        List<double[]> leftList = new ArrayList<>();
        List<double[]> rightList = new ArrayList<>();
        for (double[] row : data) {
            if (row[feat] < split) leftList.add(row);
            else rightList.add(row);
        }
        if (leftList.isEmpty() || rightList.isEmpty()) {
            return node;
        }
        node.feature = feat;
        node.split = split;
        node.left = buildTree(leftList.toArray(double[][]::new), depth + 1, maxDepth, rng);
        node.right = buildTree(rightList.toArray(double[][]::new), depth + 1, maxDepth, rng);
        return node;
    }

    private double pathLength(double[] x, ITreeNode node, int depth) {
        if (node.feature == -1 || node.left == null || node.right == null) {
            return depth + cFactor(node.size);
        }
        if (x[node.feature] < node.split) {
            return pathLength(x, node.left, depth + 1);
        }
        return pathLength(x, node.right, depth + 1);
    }

    private double cFactor(int n) {
        if (n <= 1) return 0.0;
        if (n == 2) return 1.0;
        return 2.0 * (Math.log(n - 1.0) + 0.5772156649) - (2.0 * (n - 1.0) / n);
    }
}
