package com.leonprieto.unir.tfe.dataset.service.controller;

import com.leonprieto.unir.tfe.dataset.model.metadata.EntityMetadataService;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationRequest;
import com.leonprieto.unir.tfe.dataset.service.api.RandomDatasetInitializationResult;
import com.leonprieto.unir.tfe.dataset.service.initialization.RandomDatasetInitializationService;
import com.leonprieto.unir.tfe.dataset.service.repair.DatasetRecordService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dataset")
public class DatasetController {

    private final DatasetRecordService recordService;
    private final EntityMetadataService metadataService;
    private final RandomDatasetInitializationService initializationService;

    public DatasetController(
            DatasetRecordService recordService,
            EntityMetadataService metadataService,
            RandomDatasetInitializationService initializationService) {
        this.recordService = recordService;
        this.metadataService = metadataService;
        this.initializationService = initializationService;
    }

    @GetMapping("/metadata")
    public List<EntityMetadataService.EntityMetadata> metadata() {
        return metadataService.all();
    }

    @PostMapping("/initializations/random")
    public RandomDatasetInitializationResult initializeRandom(
            @RequestBody RandomDatasetInitializationRequest request) {
        return initializationService.initialize(request);
    }

    @GetMapping("/{entityType}")
    public List<Map<String, Object>> find(
            @PathVariable String entityType,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer limit) {
        return recordService.findRecords(entityType, query, limit);
    }

    @GetMapping("/{entityType}/records/by-ids")
    public List<Map<String, Object>> getByIds(
            @PathVariable String entityType,
            @RequestParam List<Long> ids) {
        return recordService.getRecordsByIds(entityType, ids);
    }

    @GetMapping("/{entityType}/{entityId}")
    public Map<String, Object> get(@PathVariable String entityType, @PathVariable Long entityId) {
        return recordService.getRecord(entityType, entityId);
    }
}
