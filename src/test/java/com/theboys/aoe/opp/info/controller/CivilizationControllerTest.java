package com.theboys.aoe.opp.info.controller;

import com.theboys.aoe.opp.info.dto.CivilizationDto;
import com.theboys.aoe.opp.info.dto.CivilizationStatsDto;
import com.theboys.aoe.opp.info.service.Aoe4OppService;
import com.theboys.aoe.opp.info.service.GameSummaryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class CivilizationControllerTest {

    @Mock
    private Aoe4OppService aoe4OppService;

    @Mock
    private GameSummaryService gameSummaryService;

    @InjectMocks
    private CivilizationController civilizationController;

    @Test
    public void testGetCivilizations() {
        // given
        final List<CivilizationDto> civList = List.of(
                CivilizationDto.builder().withValue("abbasid_dynasty").withDisplayName("Abbasid Dynasty").build()
        );
        when(aoe4OppService.getCivilizations()).thenReturn(civList);

        // when
        final List<CivilizationDto> result = civilizationController.getCivilizations();

        // then
        assertSame(civList, result);
        verify(aoe4OppService).getCivilizations();
    }

    @Test
    public void testGetCivilizationStats_NullLeaderboard_DelegatesToService() {
        // given
        final List<CivilizationStatsDto> statsList = List.of(
                CivilizationStatsDto.builder()
                        .withCivilization("Britons")
                        .withGamesPlayed(12)
                        .withWins(7)
                        .withWinRate(0.583)
                        .build()
        );
        when(gameSummaryService.getCivilizationStats(null)).thenReturn(statsList);

        // when
        final ResponseEntity<?> result = civilizationController.getCivilizationStats(null);

        // then
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertSame(statsList, result.getBody());
        verify(gameSummaryService).getCivilizationStats(null);
    }

    @Test
    public void testGetCivilizationStats_Leaderboard_DelegatesToService() {
        // given
        final List<CivilizationStatsDto> statsList = List.of(
                CivilizationStatsDto.builder()
                        .withCivilization("Germans")
                        .withGamesPlayed(3)
                        .withWins(1)
                        .withWinRate(0.333)
                        .build()
        );
        when(gameSummaryService.getCivilizationStats("rm_1v1")).thenReturn(statsList);

        // when
        final ResponseEntity<?> result = civilizationController.getCivilizationStats("rm_1v1");

        // then
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertSame(statsList, result.getBody());
        verify(gameSummaryService).getCivilizationStats("rm_1v1");
    }

    @Test
    public void testGetCivilizationStats_BlankLeaderboard_Returns400() {
        // given & when
        final ResponseEntity<?> result = civilizationController.getCivilizationStats("   ");

        // then
        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        verify(gameSummaryService, never()).getCivilizationStats("   ");
    }
}
