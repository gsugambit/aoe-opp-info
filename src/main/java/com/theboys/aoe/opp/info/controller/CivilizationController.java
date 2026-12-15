package com.theboys.aoe.opp.info.controller;

import com.theboys.aoe.opp.info.dto.CivilizationDto;
import com.theboys.aoe.opp.info.dto.CivilizationStatsDto;
import com.theboys.aoe.opp.info.exception.ExceptionResponse;
import com.theboys.aoe.opp.info.service.Aoe4OppService;
import com.theboys.aoe.opp.info.service.GameSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequestMapping("/api/v1/aoe4-opp/civilizations")
@RestController
@RequiredArgsConstructor
public class CivilizationController {

    private final Aoe4OppService aoe4OppService;
    private final GameSummaryService gameSummaryService;

    @GetMapping
    public List<CivilizationDto> getCivilizations() {
        return aoe4OppService.getCivilizations();
    }

    @GetMapping("/stats")
    public ResponseEntity<?> getCivilizationStats(
            @RequestParam(name = "leaderboard", required = false) final String leaderboard
    ) {
        if (leaderboard != null && leaderboard.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ExceptionResponse.builder()
                            .message("leaderboard must not be blank")
                            .build());
        }

        return ResponseEntity.ok(gameSummaryService.getCivilizationStats(leaderboard));
    }
}
