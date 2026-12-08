package com.taskflow.service;

import com.taskflow.dto.productivity.ProductivityScoreResponse;

public interface ProductivityScoreService {

    ProductivityScoreResponse calculateScore(Long userId);
}
