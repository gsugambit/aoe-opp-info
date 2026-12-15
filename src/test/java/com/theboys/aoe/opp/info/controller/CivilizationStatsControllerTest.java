package com.theboys.aoe.opp.info.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.theboys.aoe.opp.info.dao.GameSummaryDao;
import com.theboys.aoe.opp.info.repository.db.GameSummaryDbRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class CivilizationStatsControllerTest {

    private static final String STATS_URL = "/api/v1/aoe4-opp/civilizations/stats";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameSummaryDbRepository gameSummaryDbRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    public void seedGameSummaries() throws Exception {
        // rm_1v1: Britons beat Germans, Britons beat Franks, Germans beat Britons
        seed("stats-g1", "rm_1v1",
            "{\"map\":\"Gorge\",\"duration\":1488,\"winningTeam\":{\"players\":[{\"name\":\"P1\",\"civilization\":\"Britons\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P2\",\"civilization\":\"Germans\"}]}]}");
        seed("stats-g2", "rm_1v1",
            "{\"map\":\"Dry Arabia\",\"duration\":1322,\"winningTeam\":{\"players\":[{\"name\":\"P1\",\"civilization\":\"Britons\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P3\",\"civilization\":\"Franks\"}]}]}");
        seed("stats-g3", "rm_1v1",
            "{\"map\":\"Gorge\",\"duration\":1611,\"winningTeam\":{\"players\":[{\"name\":\"P2\",\"civilization\":\"Germans\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P1\",\"civilization\":\"Britons\"}]}]}");
        // rm_1v1: Saxons win against two losing teams (Mongols, Ottomans)
        seed("stats-g4", "rm_1v1",
            "{\"map\":\"Gorge\",\"duration\":1488,\"winningTeam\":{\"players\":[{\"name\":\"P4\",\"civilization\":\"Saxons\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P5\",\"civilization\":\"Mongols\"}]},"
                + "{\"players\":[{\"name\":\"P6\",\"civilization\":\"Ottomans\"}]}]}");
        // rm_1v1: Mongols beat Saxons
        seed("stats-g5", "rm_1v1",
            "{\"map\":\"Kashgar\",\"duration\":1204,\"winningTeam\":{\"players\":[{\"name\":\"P5\",\"civilization\":\"Mongols\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P4\",\"civilization\":\"Saxons\"}]}]}");
        // rm_1v1: legacy payload without winningTeam/losingTeams -> must be skipped
        seed("stats-g6", "rm_1v1",
            "{\"gameId\":\"stats-g6\",\"map\":\"Dry Arabia\",\"duration\":1200,\"winReason\":\"capture_point\","
                + "\"players\":[{\"name\":\"P7\",\"civilization\":\"Britons\"},{\"name\":\"P8\",\"civilization\":\"Germans\"}]}");
        // rm_2v2: Aztecs beat Russians
        seed("stats-g7", "rm_2v2",
            "{\"map\":\"Gorge\",\"duration\":1488,\"winningTeam\":{\"players\":[{\"name\":\"P9\",\"civilization\":\"Aztecs\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P10\",\"civilization\":\"Russians\"}]}]}");
        // RM_1V1 (different case): Aztecs beat Britons -> must not match rm_1v1
        seed("stats-g8", "RM_1V1",
            "{\"map\":\"Gorge\",\"duration\":1488,\"winningTeam\":{\"players\":[{\"name\":\"P9\",\"civilization\":\"Aztecs\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"P1\",\"civilization\":\"Britons\"}]}]}");
    }

    private void seed(final String gameId, final String leaderboard, final String summaryJson) throws Exception {
        final GameSummaryDao dao = new GameSummaryDao();
        dao.setGameId(gameId);
        dao.setProfileId("3861757");
        dao.setGamerName("GSUGambit");
        dao.setLeaderboard(leaderboard);
        dao.setSummaryData(objectMapper.readTree(summaryJson));
        dao.setCreatedAt(OffsetDateTime.now());
        dao.setUpdatedAt(OffsetDateTime.now());
        gameSummaryDbRepository.save(dao);
    }

    @Test
    public void testGetCivilizationStats_Unfiltered_ReturnsSortedAggregates() throws Exception {
        // when
        mockMvc.perform(get(STATS_URL))
            // then
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(8))
            // Britons 4g/2w, Aztecs 2g/2w -> wins desc, then gamesPlayed desc
            .andExpect(jsonPath("$[0].civilization").value("Britons"))
            .andExpect(jsonPath("$[0].gamesPlayed").value(4))
            .andExpect(jsonPath("$[0].wins").value(2))
            .andExpect(jsonPath("$[0].winRate").value(0.5))
            // 1-win tie on 2 games -> civilization asc
            .andExpect(jsonPath("$[1].civilization").value("Aztecs"))
            .andExpect(jsonPath("$[1].gamesPlayed").value(2))
            .andExpect(jsonPath("$[1].wins").value(2))
            .andExpect(jsonPath("$[1].winRate").value(1.0))
            .andExpect(jsonPath("$[2].civilization").value("Germans"))
            .andExpect(jsonPath("$[2].gamesPlayed").value(2))
            .andExpect(jsonPath("$[2].wins").value(1))
            .andExpect(jsonPath("$[2].winRate").value(0.5))
            .andExpect(jsonPath("$[3].civilization").value("Mongols"))
            .andExpect(jsonPath("$[3].gamesPlayed").value(2))
            .andExpect(jsonPath("$[3].wins").value(1))
            .andExpect(jsonPath("$[3].winRate").value(0.5))
            .andExpect(jsonPath("$[4].civilization").value("Saxons"))
            .andExpect(jsonPath("$[4].gamesPlayed").value(2))
            .andExpect(jsonPath("$[4].wins").value(1))
            .andExpect(jsonPath("$[4].winRate").value(0.5))
            // 0 wins -> civilization asc
            .andExpect(jsonPath("$[5].civilization").value("Franks"))
            .andExpect(jsonPath("$[5].gamesPlayed").value(1))
            .andExpect(jsonPath("$[5].wins").value(0))
            .andExpect(jsonPath("$[5].winRate").value(0.0))
            .andExpect(jsonPath("$[6].civilization").value("Ottomans"))
            .andExpect(jsonPath("$[6].gamesPlayed").value(1))
            .andExpect(jsonPath("$[6].wins").value(0))
            .andExpect(jsonPath("$[6].winRate").value(0.0))
            .andExpect(jsonPath("$[7].civilization").value("Russians"))
            .andExpect(jsonPath("$[7].gamesPlayed").value(1))
            .andExpect(jsonPath("$[7].wins").value(0))
            .andExpect(jsonPath("$[7].winRate").value(0.0));
    }

    @Test
    public void testGetCivilizationStats_FilteredByLeaderboard() throws Exception {
        // when
        mockMvc.perform(get(STATS_URL).param("leaderboard", "rm_1v1"))
            // then
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(6))
            .andExpect(jsonPath("$[0].civilization").value("Britons"))
            .andExpect(jsonPath("$[0].gamesPlayed").value(3))
            .andExpect(jsonPath("$[0].wins").value(2))
            .andExpect(jsonPath("$[0].winRate").value(0.667))
            .andExpect(jsonPath("$[1].civilization").value("Germans"))
            .andExpect(jsonPath("$[1].gamesPlayed").value(2))
            .andExpect(jsonPath("$[1].wins").value(1))
            .andExpect(jsonPath("$[1].winRate").value(0.5))
            .andExpect(jsonPath("$[2].civilization").value("Mongols"))
            .andExpect(jsonPath("$[2].gamesPlayed").value(2))
            .andExpect(jsonPath("$[2].wins").value(1))
            .andExpect(jsonPath("$[2].winRate").value(0.5))
            .andExpect(jsonPath("$[3].civilization").value("Saxons"))
            .andExpect(jsonPath("$[3].gamesPlayed").value(2))
            .andExpect(jsonPath("$[3].wins").value(1))
            .andExpect(jsonPath("$[3].winRate").value(0.5))
            .andExpect(jsonPath("$[4].civilization").value("Franks"))
            .andExpect(jsonPath("$[4].gamesPlayed").value(1))
            .andExpect(jsonPath("$[4].wins").value(0))
            .andExpect(jsonPath("$[4].winRate").value(0.0))
            .andExpect(jsonPath("$[5].civilization").value("Ottomans"))
            .andExpect(jsonPath("$[5].gamesPlayed").value(1))
            .andExpect(jsonPath("$[5].wins").value(0))
            .andExpect(jsonPath("$[5].winRate").value(0.0));
    }

    @Test
    public void testGetCivilizationStats_LeaderboardMatchingIsCaseSensitive() throws Exception {
        // when
        mockMvc.perform(get(STATS_URL).param("leaderboard", "RM_1V1"))
            // then: only the single RM_1V1 row is returned
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].civilization").value("Aztecs"))
            .andExpect(jsonPath("$[0].gamesPlayed").value(1))
            .andExpect(jsonPath("$[0].wins").value(1))
            .andExpect(jsonPath("$[0].winRate").value(1.0))
            .andExpect(jsonPath("$[1].civilization").value("Britons"))
            .andExpect(jsonPath("$[1].gamesPlayed").value(1))
            .andExpect(jsonPath("$[1].wins").value(0))
            .andExpect(jsonPath("$[1].winRate").value(0.0));
    }

    @Test
    public void testGetCivilizationStats_OtherLeaderboard() throws Exception {
        // when
        mockMvc.perform(get(STATS_URL).param("leaderboard", "rm_2v2"))
            // then
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].civilization").value("Aztecs"))
            .andExpect(jsonPath("$[0].gamesPlayed").value(1))
            .andExpect(jsonPath("$[0].wins").value(1))
            .andExpect(jsonPath("$[0].winRate").value(1.0))
            .andExpect(jsonPath("$[1].civilization").value("Russians"))
            .andExpect(jsonPath("$[1].gamesPlayed").value(1))
            .andExpect(jsonPath("$[1].wins").value(0))
            .andExpect(jsonPath("$[1].winRate").value(0.0));
    }

    @Test
    public void testGetCivilizationStats_BlankLeaderboard_Returns400() throws Exception {
        // when & then
        mockMvc.perform(get(STATS_URL).param("leaderboard", ""))
            .andExpect(status().isBadRequest());
    }

    @Test
    public void testGetCivilizations_RootEndpointUnchanged() throws Exception {
        // when
        mockMvc.perform(get("/api/v1/aoe4-opp/civilizations"))
            // then
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(23))
            .andExpect(jsonPath("$[?(@.value == 'english')].displayName").value("English"));
    }
}
