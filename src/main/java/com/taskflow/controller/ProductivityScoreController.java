package com.taskflow.controller;

import com.taskflow.dto.productivity.ProductivityScoreResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.ProductivityScoreService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/productivity")
public class ProductivityScoreController {

    private final ProductivityScoreService productivityScoreService;

    public ProductivityScoreController(ProductivityScoreService productivityScoreService) {
        this.productivityScoreService = productivityScoreService;
    }

    @GetMapping("/score")
    public ResponseEntity<ProductivityScoreResponse> getProductivityScore() {
        return ResponseEntity.ok(
            productivityScoreService.calculateScore(SecurityUtils.getCurrentUserId())
        );
    }
}
