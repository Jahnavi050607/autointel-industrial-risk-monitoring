package com.autointel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.autointel.service.DataLoaderService;
import com.autointel.service.PipelineService;
import com.autointel.service.RiskDetectionService.AnalysisResult;

@SpringBootTest
class AutointelApplicationTests {

    @Autowired
    private DataLoaderService dataLoader;

    @Autowired
    private PipelineService pipeline;

    @Test
    void contextLoadsAndPipelineDetectsRisks() {
        assertThat(dataLoader.getData().getProductionLogs()).hasSize(750);
        assertThat(dataLoader.getData().getMachineStatus()).hasSize(72);
        AnalysisResult res = pipeline.ensureReady();
        assertThat(res.risks).isNotEmpty();
        assertThat(res.models).containsKeys("isolation_forest", "random_forest", "xgboost");
    }
}
