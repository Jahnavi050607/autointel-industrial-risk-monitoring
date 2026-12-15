package com.autointel.ml;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModelEvaluation {

    private ModelEvaluation() {}

    public static final Map<String, String> VERDICT_TEXT = Map.of(
            "useful", "Clearly better than the baseline on held-out data.",
            "weak", "Only slightly better than the baseline. Treat predictions as a hint, not a forecast.",
            "no_better_than_baseline", "Not better than the baseline. Predictions are shown for transparency only; rules drive the alerts.",
            "insufficient_data", "Too little labelled data to evaluate reliably."
    );

    public static Map<String, Object> classificationReport(
            int[] yTrue,
            int[] yPred,
            int[] baselinePred,
            double[] yProba,
            int numClasses) {
        double acc = accuracy(yTrue, yPred);
        double baseAcc = accuracy(yTrue, baselinePred);
        double f1 = macroF1(yTrue, yPred, numClasses);
        double baseF1 = macroF1(yTrue, baselinePred, numClasses);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("accuracy", round3(acc));
        report.put("macro_f1", round3(f1));
        report.put("baseline_accuracy", round3(baseAcc));
        report.put("baseline_macro_f1", round3(baseF1));
        report.put("test_size", yTrue.length);

        Double rocAuc = null;
        if (yProba != null && numClasses == 2) {
            rocAuc = computeRocAuc(yTrue, yProba);
            if (rocAuc != null) {
                report.put("roc_auc", round3(rocAuc));
            }
        }
        String verdict = verdict(report);
        report.put("verdict", verdict);
        return report;
    }

    public static String verdict(Map<String, Object> r) {
        double acc = ((Number) r.get("accuracy")).doubleValue();
        double baseAcc = ((Number) r.get("baseline_accuracy")).doubleValue();
        double f1 = ((Number) r.get("macro_f1")).doubleValue();
        double baseF1 = ((Number) r.get("baseline_macro_f1")).doubleValue();
        int testSize = ((Number) r.get("test_size")).intValue();
        Double auc = r.get("roc_auc") instanceof Number n ? n.doubleValue() : null;

        double gain = f1 - baseF1;
        if (acc < baseAcc - 0.02 && auc == null) {
            gain = Math.min(gain, 0.0);
        }
        if (testSize < 30) {
            return "insufficient_data";
        }
        if ((auc != null && auc >= 0.75) || gain >= 0.15) {
            return "useful";
        }
        if ((auc != null && auc >= 0.6) || gain >= 0.05) {
            return "weak";
        }
        return "no_better_than_baseline";
    }

    private static double accuracy(int[] yTrue, int[] yPred) {
        if (yTrue.length == 0) return 0.0;
        int ok = 0;
        for (int i = 0; i < yTrue.length; i++) {
            if (yTrue[i] == yPred[i]) ok++;
        }
        return (double) ok / yTrue.length;
    }

    private static double macroF1(int[] yTrue, int[] yPred, int numClasses) {
        double sum = 0.0;
        for (int c = 0; c < numClasses; c++) {
            int tp = 0, fp = 0, fn = 0;
            for (int i = 0; i < yTrue.length; i++) {
                if (yTrue[i] == c && yPred[i] == c) tp++;
                else if (yTrue[i] != c && yPred[i] == c) fp++;
                else if (yTrue[i] == c && yPred[i] != c) fn++;
            }
            double denom = 2.0 * tp + fp + fn;
            sum += denom == 0.0 ? 0.0 : (2.0 * tp) / denom;
        }
        return sum / numClasses;
    }

    private static Double computeRocAuc(int[] yTrue, double[] yProba) {
        int pos = 0, neg = 0;
        for (int y : yTrue) {
            if (y == 1) pos++;
            else neg++;
        }
        if (pos == 0 || neg == 0) return null;

        List<double[]> pairs = new ArrayList<>(yTrue.length);
        for (int i = 0; i < yTrue.length; i++) {
            pairs.add(new double[]{yProba[i], yTrue[i]});
        }
        pairs.sort(Comparator.comparingDouble(a -> a[0]));

        double rankSum = 0.0;
        int i = 0;
        while (i < pairs.size()) {
            int j = i + 1;
            while (j < pairs.size() && Double.compare(pairs.get(j)[0], pairs.get(i)[0]) == 0) {
                j++;
            }
            double avgRank = (i + 1 + j) / 2.0;
            for (int k = i; k < j; k++) {
                if (pairs.get(k)[1] == 1.0) {
                    rankSum += avgRank;
                }
            }
            i = j;
        }
        return (rankSum - pos * (pos + 1) / 2.0) / ((double) pos * neg);
    }

    public static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
