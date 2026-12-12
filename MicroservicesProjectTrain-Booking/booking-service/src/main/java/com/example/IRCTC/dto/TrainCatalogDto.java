package com.example.IRCTC.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** Response wrapper returned by train-service's all-trains endpoint. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TrainCatalogDto(String message, List<TrainDto> data) {}
