package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.StatsResponse;
import com.safelink.safelink_limpopo.service.StatsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/stats: public, aggregate numbers only (see StatsService). */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    @Autowired
    private StatsService statsService;

    @GetMapping
    public StatsResponse stats() {
        return statsService.build();
    }
}
