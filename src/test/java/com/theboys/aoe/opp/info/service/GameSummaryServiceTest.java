package com.theboys.aoe.opp.info.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.theboys.aoe.opp.info.dao.GameSummaryDao;
import com.theboys.aoe.opp.info.dto.CivilizationStatsDto;
import com.theboys.aoe.opp.info.dto.GameAnalysisResponse;
import com.theboys.aoe.opp.info.dto.MatchupAnalysisRequest;
import com.theboys.aoe.opp.info.dto.MatchupAnalysisResponse;
import com.theboys.aoe.opp.info.dto.MatchupPlayerDto;
import com.theboys.aoe.opp.info.dto.PlayerGameAnalysisDto;
import com.theboys.aoe.opp.info.dto.PlayerMatchupResultDto;
import com.theboys.aoe.opp.info.dto.PlayerSummaryDto;
import com.theboys.aoe.opp.info.exception.BusinessException;
import com.theboys.aoe.opp.info.exception.NotFoundException;
import com.theboys.aoe.opp.info.repository.db.GameSummaryDbRepository;
import com.theboys.aoe.opp.info.repository.http.GameSummaryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class GameSummaryServiceTest {

    @Mock
    private GameSummaryRepository gameSummaryRepository;

    @Mock
    private GameSummaryDbRepository gameSummaryDbRepository;

    @Mock
    private PlayerSummaryAnalysisService playerSummaryAnalysisService;

    private ObjectMapper objectMapper;

    private GameSummaryService gameSummaryService;

    @BeforeEach
    public void setUp() {
        objectMapper = new ObjectMapper();
        gameSummaryService = new GameSummaryService(
                gameSummaryRepository,
                gameSummaryDbRepository,
                playerSummaryAnalysisService,
                objectMapper
        );
    }

    @Test
    public void testScrape_NewEntity() {
        // given
        final String profileId = "3861757";
        final String gamerName = "GSUGambit";
        final String gameId = "223729268";
        final String leaderboard = "rm_1v1";
        final Integer page = 1;
        final String rawJson = "{\"summary\": true, \"duration\": 1200}";

        when(gameSummaryRepository.scrape(profileId, gamerName, gameId, leaderboard, page)).thenReturn(rawJson);
        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.empty());

        // when
        final String actualResponse = gameSummaryService.scrape(profileId, gamerName, gameId, leaderboard, page);

        // then
        assertEquals(rawJson, actualResponse);
        final ArgumentCaptor<GameSummaryDao> captor = ArgumentCaptor.forClass(GameSummaryDao.class);
        verify(gameSummaryDbRepository).save(captor.capture());
        final GameSummaryDao savedDao = captor.getValue();
        assertEquals(gameId, savedDao.getGameId());
        assertEquals(profileId, savedDao.getProfileId());
        assertEquals(gamerName, savedDao.getGamerName());
        assertEquals(leaderboard, savedDao.getLeaderboard());
        assertNotNull(savedDao.getSummaryData());
        assertNotNull(savedDao.getCreatedAt());
        assertNotNull(savedDao.getUpdatedAt());
    }

    @Test
    public void testScrape_ExistingEntity_UpdatesIdempotently() {
        // given
        final String profileId = "3861757";
        final String gamerName = "GSUGambit";
        final String gameId = "223729268";
        final String leaderboard = "rm_1v1";
        final Integer page = 1;
        final String rawJson = "{\"summary\": true, \"updated\": true}";

        final GameSummaryDao existingDao = new GameSummaryDao();
        final OffsetDateTime initialCreated = OffsetDateTime.now().minusDays(1);
        existingDao.setGameId(gameId);
        existingDao.setCreatedAt(initialCreated);

        when(gameSummaryRepository.scrape(profileId, gamerName, gameId, leaderboard, page)).thenReturn(rawJson);
        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.of(existingDao));

        // when
        final String actualResponse = gameSummaryService.scrape(profileId, gamerName, gameId, leaderboard, page);

        // then
        assertEquals(rawJson, actualResponse);
        final ArgumentCaptor<GameSummaryDao> captor = ArgumentCaptor.forClass(GameSummaryDao.class);
        verify(gameSummaryDbRepository).save(captor.capture());
        final GameSummaryDao savedDao = captor.getValue();
        assertEquals(initialCreated, savedDao.getCreatedAt());
        assertEquals("rm_1v1", savedDao.getLeaderboard());
        assertNotNull(savedDao.getUpdatedAt());
    }

    @Test
    public void testScrape_InvalidJson_ThrowsBusinessException() {
        // given
        final String profileId = "3861757";
        final String gamerName = "GSUGambit";
        final String gameId = "223729268";
        final String leaderboard = "rm_1v1";
        final Integer page = 1;

        when(gameSummaryRepository.scrape(profileId, gamerName, gameId, leaderboard, page)).thenReturn("invalid json");

        // when & then
        assertThrows(BusinessException.class, () ->
                gameSummaryService.scrape(profileId, gamerName, gameId, leaderboard, page)
        );
    }

    @Test
    public void testGetGameSummary_Found() throws Exception {
        // given
        final String gameId = "223729268";
        final JsonNode node = objectMapper.readTree("{\"id\": \"223729268\"}");
        final GameSummaryDao dao = new GameSummaryDao();
        dao.setGameId(gameId);
        dao.setSummaryData(node);

        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.of(dao));

        // when
        final String result = gameSummaryService.getGameSummary(gameId);

        // then
        assertTrue(result.contains("223729268"));
    }

    @Test
    public void testGetGameSummary_NotFound() {
        // given
        final String gameId = "999999";
        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.empty());

        // when & then
        assertThrows(NotFoundException.class, () -> gameSummaryService.getGameSummary(gameId));
    }

    @Test
    public void testScrapeMatchup_FullCacheHit_BypassesHttpFetch() throws Exception {
        // given
        final MatchupPlayerDto player = MatchupPlayerDto.builder()
                .withProfileId("111")
                .withGamerName("PlayerOne")
                .withCivilization("english")
                .withLeaderboard("rm_solo")
                .build();
        final MatchupAnalysisRequest request = MatchupAnalysisRequest.builder()
                .withPlayers(List.of(player))
                .build();

        final Map<String, String> urls = new LinkedHashMap<>();
        urls.put("g1", "https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");
        urls.put("g2", "https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2");

        when(gameSummaryRepository.scrapeRecentGameUrls("111", "PlayerOne", "english", "rm_solo", 10))
                .thenReturn(urls);

        final GameSummaryDao dao1 = new GameSummaryDao();
        dao1.setGameId("g1");
        dao1.setSummaryData(objectMapper.readTree("{\"duration\": 100, \"finishedAt\": 1234567}"));

        final GameSummaryDao dao2 = new GameSummaryDao();
        dao2.setGameId("g2");
        dao2.setSummaryData(objectMapper.readTree("{\"duration\": 200, \"finishedAt\": 2345678}"));

        when(gameSummaryDbRepository.findByGameId("g1")).thenReturn(Optional.of(dao1));
        when(gameSummaryDbRepository.findByGameId("g2")).thenReturn(Optional.of(dao2));

        final PlayerSummaryDto dummySummary = PlayerSummaryDto.builder().withAverageApm(150.0).build();
        when(playerSummaryAnalysisService.analyzePlayerSummaries(
                org.mockito.ArgumentMatchers.eq("111"),
                org.mockito.ArgumentMatchers.eq("PlayerOne"),
                org.mockito.ArgumentMatchers.anyList()
        )).thenReturn(dummySummary);

        // when
        final MatchupAnalysisResponse response = gameSummaryService.scrapeMatchup(request);

        // then
        assertNotNull(response);
        assertEquals(1, response.getResults().size());
        assertEquals(List.of("g1", "g2"), response.getResults().get(0).getGameIds());
        assertEquals(dummySummary, response.getResults().get(0).getSummary());

        verify(gameSummaryRepository, never()).fetchGameSummaryJson(anyString());
        verify(gameSummaryDbRepository, never()).save(any(GameSummaryDao.class));
    }

    @Test
    public void testScrapeMatchup_FullCacheMiss() {
        // given
        final MatchupPlayerDto player1 = MatchupPlayerDto.builder()
                .withProfileId("111")
                .withGamerName("PlayerOne")
                .withCivilization("english")
                .withLeaderboard("rm_solo")
                .build();
        final MatchupPlayerDto player2 = MatchupPlayerDto.builder()
                .withProfileId("222")
                .withGamerName("PlayerTwo")
                .withCivilization("french")
                .withLeaderboard("rm_solo")
                .build();

        final MatchupAnalysisRequest request = MatchupAnalysisRequest.builder()
                .withPlayers(List.of(player1, player2))
                .build();

        final Map<String, String> player1Urls = new LinkedHashMap<>();
        player1Urls.put("g1", "https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");
        player1Urls.put("g2", "https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2");

        final Map<String, String> player2Urls = new LinkedHashMap<>();
        player2Urls.put("g3", "https://aoe4world.com/players/222-PlayerTwo/games/g3?sig=3");

        when(gameSummaryRepository.scrapeRecentGameUrls("111", "PlayerOne", "english", "rm_solo", 10))
                .thenReturn(player1Urls);
        when(gameSummaryRepository.scrapeRecentGameUrls("222", "PlayerTwo", "french", "rm_solo", 10))
                .thenReturn(player2Urls);

        when(gameSummaryDbRepository.findByGameId("g1")).thenReturn(Optional.empty());
        when(gameSummaryDbRepository.findByGameId("g2")).thenReturn(Optional.empty());
        when(gameSummaryDbRepository.findByGameId("g3")).thenReturn(Optional.empty());

        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1"))
                .thenReturn(Optional.of("{\"duration\": 100, \"finishedAt\": 1000}"));
        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2"))
                .thenReturn(Optional.of("{\"duration\": 200, \"finishedAt\": 2000}"));
        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/222-PlayerTwo/games/g3?sig=3"))
                .thenReturn(Optional.of("{\"duration\": 300, \"finishedAt\": 3000}"));

        final PlayerSummaryDto dummySummary1 = PlayerSummaryDto.builder().withAverageApm(150.0).build();
        final PlayerSummaryDto dummySummary2 = PlayerSummaryDto.builder().withAverageApm(120.0).build();
        when(playerSummaryAnalysisService.analyzePlayerSummaries(
                org.mockito.ArgumentMatchers.eq("111"),
                org.mockito.ArgumentMatchers.eq("PlayerOne"),
                org.mockito.ArgumentMatchers.anyList()
        )).thenReturn(dummySummary1);
        when(playerSummaryAnalysisService.analyzePlayerSummaries(
                org.mockito.ArgumentMatchers.eq("222"),
                org.mockito.ArgumentMatchers.eq("PlayerTwo"),
                org.mockito.ArgumentMatchers.anyList()
        )).thenReturn(dummySummary2);

        // when
        final MatchupAnalysisResponse response = gameSummaryService.scrapeMatchup(request);

        // then
        assertNotNull(response);
        assertEquals(2, response.getResults().size());

        final PlayerMatchupResultDto res1 = response.getResults().get(0);
        assertEquals("111", res1.getProfileId());
        assertEquals("PlayerOne", res1.getGamerName());
        assertEquals("english", res1.getCivilization());
        assertEquals(List.of("g1", "g2"), res1.getGameIds());
        assertEquals(dummySummary1, res1.getSummary());

        final PlayerMatchupResultDto res2 = response.getResults().get(1);
        assertEquals("222", res2.getProfileId());
        assertEquals("PlayerTwo", res2.getGamerName());
        assertEquals("french", res2.getCivilization());
        assertEquals(List.of("g3"), res2.getGameIds());
        assertEquals(dummySummary2, res2.getSummary());

        verify(gameSummaryDbRepository).save(org.mockito.ArgumentMatchers.argThat(dao -> "g1".equals(dao.getGameId())));
        verify(gameSummaryDbRepository).save(org.mockito.ArgumentMatchers.argThat(dao -> "g2".equals(dao.getGameId())));
        verify(gameSummaryDbRepository).save(org.mockito.ArgumentMatchers.argThat(dao -> "g3".equals(dao.getGameId())));
    }

    @Test
    public void testScrapeMatchup_PartialCacheHit_FinishedAndUnfinished() throws Exception {
        // given
        final MatchupPlayerDto player = MatchupPlayerDto.builder()
                .withProfileId("111")
                .withGamerName("PlayerOne")
                .withCivilization("english")
                .withLeaderboard("rm_solo")
                .build();
        final MatchupAnalysisRequest request = MatchupAnalysisRequest.builder()
                .withPlayers(List.of(player))
                .build();

        final Map<String, String> urls = new LinkedHashMap<>();
        urls.put("g1", "https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");
        urls.put("g2", "https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2");
        urls.put("g3", "https://aoe4world.com/players/111-PlayerOne/games/g3?sig=3");

        when(gameSummaryRepository.scrapeRecentGameUrls("111", "PlayerOne", "english", "rm_solo", 10))
                .thenReturn(urls);

        // g1 is cached and finished
        final GameSummaryDao dao1 = new GameSummaryDao();
        dao1.setGameId("g1");
        dao1.setSummaryData(objectMapper.readTree("{\"duration\": 100, \"finishedAt\": 1234567}"));
        when(gameSummaryDbRepository.findByGameId("g1")).thenReturn(Optional.of(dao1));

        // g2 is in DB but unfinished (finishedAt is null)
        final GameSummaryDao dao2 = new GameSummaryDao();
        dao2.setGameId("g2");
        dao2.setSummaryData(objectMapper.readTree("{\"duration\": 200, \"finishedAt\": null}"));
        when(gameSummaryDbRepository.findByGameId("g2")).thenReturn(Optional.of(dao2));

        // g3 is not in DB
        when(gameSummaryDbRepository.findByGameId("g3")).thenReturn(Optional.empty());

        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2"))
                .thenReturn(Optional.of("{\"duration\": 250, \"finishedAt\": 2222222}"));
        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g3?sig=3"))
                .thenReturn(Optional.of("{\"duration\": 300, \"finishedAt\": 3333333}"));

        final PlayerSummaryDto dummySummary = PlayerSummaryDto.builder().withAverageApm(150.0).build();
        when(playerSummaryAnalysisService.analyzePlayerSummaries(
                org.mockito.ArgumentMatchers.eq("111"),
                org.mockito.ArgumentMatchers.eq("PlayerOne"),
                org.mockito.ArgumentMatchers.anyList()
        )).thenReturn(dummySummary);

        // when
        final MatchupAnalysisResponse response = gameSummaryService.scrapeMatchup(request);

        // then
        assertNotNull(response);
        assertEquals(1, response.getResults().size());
        assertEquals(List.of("g1", "g2", "g3"), response.getResults().get(0).getGameIds());

        verify(gameSummaryRepository, never()).fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");
        verify(gameSummaryRepository).fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2");
        verify(gameSummaryRepository).fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g3?sig=3");

        verify(gameSummaryDbRepository).save(org.mockito.ArgumentMatchers.argThat(dao -> "g2".equals(dao.getGameId())));
        verify(gameSummaryDbRepository).save(org.mockito.ArgumentMatchers.argThat(dao -> "g3".equals(dao.getGameId())));
    }

    @Test
    public void testScrapeMatchup_EmptyOrNullRequest() {
        // when
        final MatchupAnalysisResponse resNull = gameSummaryService.scrapeMatchup(null);
        final MatchupAnalysisResponse resEmpty = gameSummaryService.scrapeMatchup(
                MatchupAnalysisRequest.builder().withPlayers(Collections.emptyList()).build()
        );

        // then
        assertNotNull(resNull);
        assertTrue(resNull.getResults().isEmpty());
        assertNotNull(resEmpty);
        assertTrue(resEmpty.getResults().isEmpty());
    }

    @Test
    public void testScrapeMatchup_ExistingEntityUpdatePreservesCreatedAt() {
        // given
        final MatchupPlayerDto player = MatchupPlayerDto.builder()
                .withProfileId("111")
                .withGamerName("PlayerOne")
                .withCivilization("english")
                .withLeaderboard("rm_solo")
                .build();
        final MatchupAnalysisRequest request = MatchupAnalysisRequest.builder()
                .withPlayers(List.of(player))
                .build();

        final OffsetDateTime originalCreatedAt = OffsetDateTime.now().minusDays(5);
        final GameSummaryDao existingDao = new GameSummaryDao();
        existingDao.setGameId("g1");
        existingDao.setCreatedAt(originalCreatedAt);

        final Map<String, String> urls = new LinkedHashMap<>();
        urls.put("g1", "https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");

        when(gameSummaryRepository.scrapeRecentGameUrls("111", "PlayerOne", "english", "rm_solo", 10))
                .thenReturn(urls);
        when(gameSummaryDbRepository.findByGameId("g1")).thenReturn(Optional.of(existingDao));
        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1"))
                .thenReturn(Optional.of("{\"duration\": 500, \"finishedAt\": 12345}"));

        // when
        final MatchupAnalysisResponse response = gameSummaryService.scrapeMatchup(request);

        // then
        assertNotNull(response);
        assertEquals(1, response.getResults().size());
        assertEquals(List.of("g1"), response.getResults().get(0).getGameIds());

        final ArgumentCaptor<GameSummaryDao> captor = ArgumentCaptor.forClass(GameSummaryDao.class);
        verify(gameSummaryDbRepository).save(captor.capture());
        final GameSummaryDao savedDao = captor.getValue();
        assertEquals(originalCreatedAt, savedDao.getCreatedAt());
        assertNotNull(savedDao.getUpdatedAt());
        assertEquals("PlayerOne", savedDao.getGamerName());
    }

    @Test
    public void testScrapeMatchup_PartialFailureGraceful() {
        // given
        final MatchupPlayerDto player1 = MatchupPlayerDto.builder()
                .withProfileId("111")
                .withGamerName("PlayerOne")
                .withCivilization("english")
                .withLeaderboard("rm_solo")
                .build();
        final MatchupPlayerDto player2 = MatchupPlayerDto.builder()
                .withProfileId("222")
                .withGamerName("PlayerTwo")
                .withCivilization("french")
                .withLeaderboard("rm_solo")
                .build();

        final MatchupAnalysisRequest request = MatchupAnalysisRequest.builder()
                .withPlayers(List.of(player1, player2))
                .build();

        final Map<String, String> player1Urls = new LinkedHashMap<>();
        player1Urls.put("g1", "https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1");
        player1Urls.put("g2", "https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2");

        when(gameSummaryRepository.scrapeRecentGameUrls("111", "PlayerOne", "english", "rm_solo", 10))
                .thenReturn(player1Urls);
        when(gameSummaryRepository.scrapeRecentGameUrls("222", "PlayerTwo", "french", "rm_solo", 10))
                .thenThrow(new RuntimeException("Network timeout"));

        when(gameSummaryDbRepository.findByGameId("g1")).thenReturn(Optional.empty());
        when(gameSummaryDbRepository.findByGameId("g2")).thenReturn(Optional.empty());

        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g1?sig=1"))
                .thenReturn(Optional.of("invalid json"));
        when(gameSummaryRepository.fetchGameSummaryJson("https://aoe4world.com/players/111-PlayerOne/games/g2?sig=2"))
                .thenReturn(Optional.of("{\"duration\": 200, \"finishedAt\": 2222}"));

        // when
        final MatchupAnalysisResponse response = gameSummaryService.scrapeMatchup(request);

        // then
        assertNotNull(response);
        assertEquals(2, response.getResults().size());
        assertEquals(List.of("g2"), response.getResults().get(0).getGameIds());
        assertTrue(response.getResults().get(1).getGameIds().isEmpty());
    }

    @Test
    public void testGetGameAnalysis_Success() throws Exception {
        // given
        final String gameId = "223729268";
        final String json = "{\"map\":\"Gorge\",\"duration\":2188,\"leaderboard\":\"rm_1v1\",\"players\":[]}";
        final JsonNode summaryData = objectMapper.readTree(json);

        final GameSummaryDao dao = new GameSummaryDao();
        dao.setGameId(gameId);
        dao.setLeaderboard("rm_1v1");
        dao.setSummaryData(summaryData);

        final PlayerGameAnalysisDto playerDto = PlayerGameAnalysisDto.builder()
                .withProfileId("3861757")
                .withName("GSUGambit")
                .withCivilization("english")
                .withResult("win")
                .withApm(145)
                .build();

        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.of(dao));
        when(playerSummaryAnalysisService.analyzeGamePlayers(summaryData)).thenReturn(List.of(playerDto));

        // when
        final GameAnalysisResponse response = gameSummaryService.getGameAnalysis(gameId);

        // then
        assertNotNull(response);
        assertEquals(gameId, response.getGameId());
        assertEquals("rm_1v1", response.getLeaderboard());
        assertEquals("Gorge", response.getMapName());
        assertEquals(2188, response.getDurationSeconds());
        assertEquals(1, response.getPlayers().size());
        assertEquals("GSUGambit", response.getPlayers().get(0).getName());
        verify(gameSummaryDbRepository).findByGameId(gameId);
        verify(playerSummaryAnalysisService).analyzeGamePlayers(summaryData);
    }

    @Test
    public void testGetGameAnalysis_NotFound() {
        // given
        final String gameId = "999999";
        when(gameSummaryDbRepository.findByGameId(gameId)).thenReturn(Optional.empty());

        // when & then
        assertThrows(NotFoundException.class, () -> gameSummaryService.getGameAnalysis(gameId));
        verify(gameSummaryDbRepository).findByGameId(gameId);
    }

    @Test
    public void testParseGameAnalysis_NullOrEmptySummaryData() {
        // when
        final GameAnalysisResponse response = gameSummaryService.parseGameAnalysis("123", null, "rm_solo");

        // then
        assertNotNull(response);
        assertEquals("123", response.getGameId());
        assertEquals("rm_solo", response.getLeaderboard());
        assertNotNull(response.getPlayers());
        assertTrue(response.getPlayers().isEmpty());
    }

    @Test
    public void testParseGameAnalysis_FallbackLeaderboard() throws Exception {
        // given
        final String json = "{\"map\":\"Dry Arabia\",\"duration\":1200}";
        final JsonNode summaryData = objectMapper.readTree(json);
        when(playerSummaryAnalysisService.analyzeGamePlayers(summaryData)).thenReturn(Collections.emptyList());

        // when
        final GameAnalysisResponse response = gameSummaryService.parseGameAnalysis("123", summaryData, "rm_fallback");

        // then
        assertNotNull(response);
        assertEquals("123", response.getGameId());
        assertEquals("rm_fallback", response.getLeaderboard());
        assertEquals("Dry Arabia", response.getMapName());
        assertEquals(1200, response.getDurationSeconds());
        assertTrue(response.getPlayers().isEmpty());
    }

    private GameSummaryDao statsDao(final String gameId, final String summaryDataJson) throws Exception {
        final GameSummaryDao dao = new GameSummaryDao();
        dao.setGameId(gameId);
        dao.setProfileId("3861757");
        dao.setGamerName("GSUGambit");
        dao.setLeaderboard("rm_1v1");
        if (summaryDataJson != null) {
            dao.setSummaryData(objectMapper.readTree(summaryDataJson));
        }
        return dao;
    }

    private String winLoseRow(final String winner, final String loser) {
        return "{\"winningTeam\":{\"players\":[{\"name\":\"p1\",\"civilization\":\"" + winner + "\"}]},"
            + "\"losingTeams\":[{\"players\":[{\"name\":\"p2\",\"civilization\":\"" + loser + "\"}]}]}";
    }

    private CivilizationStatsDto statsFor(final List<CivilizationStatsDto> stats, final String civilization) {
        return stats.stream()
            .filter(dto -> civilization.equals(dto.getCivilization()))
            .findFirst()
            .orElseThrow();
    }

    @Test
    public void testGetCivilizationStats_MixedWinningAndLosingRows() throws Exception {
        // given
        final GameSummaryDao row1 = statsDao("g1", winLoseRow("Britons", "Germans"));
        final GameSummaryDao row2 = statsDao("g2", winLoseRow("Germans", "Britons"));
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(row1, row2));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(2, stats.size());
        final CivilizationStatsDto britons = statsFor(stats, "Britons");
        assertEquals(2, britons.getGamesPlayed());
        assertEquals(1, britons.getWins());
        assertEquals(0.5, britons.getWinRate(), 0.0001);
        final CivilizationStatsDto germans = statsFor(stats, "Germans");
        assertEquals(2, germans.getGamesPlayed());
        assertEquals(1, germans.getWins());
        assertEquals(0.5, germans.getWinRate(), 0.0001);
        verify(gameSummaryDbRepository).findAll();
    }

    @Test
    public void testGetCivilizationStats_NullOrMissingWinningTeam() throws Exception {
        // given
        final GameSummaryDao row1 = statsDao("g1",
            "{\"winningTeam\":null,\"losingTeams\":[{\"players\":[{\"name\":\"p1\",\"civilization\":\"Britons\"}]}]}");
        final GameSummaryDao row2 = statsDao("g2",
            "{\"losingTeams\":[{\"players\":[{\"name\":\"p1\",\"civilization\":\"Britons\"},{\"name\":\"p2\",\"civilization\":\"Germans\"}]}]}");
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(row1, row2));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(2, stats.size());
        final CivilizationStatsDto britons = statsFor(stats, "Britons");
        assertEquals(2, britons.getGamesPlayed());
        assertEquals(0, britons.getWins());
        assertEquals(0.0, britons.getWinRate(), 0.0001);
        final CivilizationStatsDto germans = statsFor(stats, "Germans");
        assertEquals(1, germans.getGamesPlayed());
        assertEquals(0, germans.getWins());
        assertEquals(0.0, germans.getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_NullOrNonObjectSummaryData_Skipped() throws Exception {
        // given
        final GameSummaryDao nullData = statsDao("g1", null);
        final GameSummaryDao numberNode = statsDao("g2", "123");
        final GameSummaryDao textNode = statsDao("g3", "\"just a string\"");
        final GameSummaryDao valid = statsDao("g4",
            "{\"winningTeam\":{\"players\":[{\"name\":\"p1\",\"civilization\":\"Britons\"}]},\"losingTeams\":[]}");
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(nullData, numberNode, textNode, valid));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(1, stats.size());
        assertEquals("Britons", stats.get(0).getCivilization());
        assertEquals(1, stats.get(0).getGamesPlayed());
        assertEquals(1, stats.get(0).getWins());
        assertEquals(1.0, stats.get(0).getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_MissingBlankOrNonTextCivilization_Skipped() throws Exception {
        // given
        final GameSummaryDao row = statsDao("g1",
            "{\"winningTeam\":{\"players\":["
                + "{\"name\":\"p1\"},"
                + "{\"name\":\"p2\",\"civilization\":\"\"},"
                + "{\"name\":\"p3\",\"civilization\":\"   \"},"
                + "{\"name\":\"p4\",\"civilization\":42},"
                + "{\"name\":\"p5\",\"civilization\":\"Britons\"}"
                + "]},\"losingTeams\":[]}");
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(row));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(1, stats.size());
        assertEquals("Britons", stats.get(0).getCivilization());
        assertEquals(1, stats.get(0).getGamesPlayed());
        assertEquals(1, stats.get(0).getWins());
        assertEquals(1.0, stats.get(0).getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_DuplicateCivInSameTeam_CountedOnce() throws Exception {
        // given
        final GameSummaryDao row = statsDao("g1",
            "{\"winningTeam\":{\"players\":[{\"name\":\"p1\",\"civilization\":\"Britons\"},{\"name\":\"p2\",\"civilization\":\"Britons\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"p3\",\"civilization\":\"Germans\"},{\"name\":\"p4\",\"civilization\":\"Germans\"}]}]}");
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(row));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(2, stats.size());
        final CivilizationStatsDto britons = statsFor(stats, "Britons");
        assertEquals(1, britons.getGamesPlayed());
        assertEquals(1, britons.getWins());
        assertEquals(1.0, britons.getWinRate(), 0.0001);
        final CivilizationStatsDto germans = statsFor(stats, "Germans");
        assertEquals(1, germans.getGamesPlayed());
        assertEquals(0, germans.getWins());
        assertEquals(0.0, germans.getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_DuplicateCivWinningAndLosing_CountedOncePerGame() throws Exception {
        // given
        final GameSummaryDao row = statsDao("g1",
            "{\"winningTeam\":{\"players\":[{\"name\":\"p1\",\"civilization\":\"Britons\"}]},"
                + "\"losingTeams\":[{\"players\":[{\"name\":\"p2\",\"civilization\":\"Britons\"},{\"name\":\"p3\",\"civilization\":\"Germans\"}]}]}");
        when(gameSummaryDbRepository.findAll()).thenReturn(List.of(row));

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        final CivilizationStatsDto britons = statsFor(stats, "Britons");
        assertEquals(1, britons.getGamesPlayed());
        assertEquals(1, britons.getWins());
        assertEquals(1.0, britons.getWinRate(), 0.0001);
        final CivilizationStatsDto germans = statsFor(stats, "Germans");
        assertEquals(1, germans.getGamesPlayed());
        assertEquals(0, germans.getWins());
        assertEquals(0.0, germans.getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_EmptyTable_ReturnsEmptyList() {
        // given
        when(gameSummaryDbRepository.findAll()).thenReturn(Collections.emptyList());

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertNotNull(stats);
        assertTrue(stats.isEmpty());
    }

    @Test
    public void testGetCivilizationStats_Rounding_HalfUp() throws Exception {
        // given: Britons 1w/3g (1/3), Germans 1w/2g, Franks 1w/2g, Huns 2w/3g (2/3), Ottomans 2w/3g (2/3), Aztecs 1w/1g
        final List<GameSummaryDao> rows = new ArrayList<>();
        rows.add(statsDao("g1", winLoseRow("Britons", "Germans")));
        rows.add(statsDao("g2", winLoseRow("Franks", "Britons")));
        rows.add(statsDao("g3", winLoseRow("Germans", "Franks")));
        rows.add(statsDao("g4", winLoseRow("Huns", "Mongols")));
        rows.add(statsDao("g5", winLoseRow("Huns", "Saxons")));
        rows.add(statsDao("g6", winLoseRow("Aztecs", "Huns")));
        rows.add(statsDao("g7", winLoseRow("Ottomans", "Czechs")));
        rows.add(statsDao("g8", winLoseRow("Ottomans", "Britons")));
        rows.add(statsDao("g9", winLoseRow("Czechs", "Ottomans")));
        when(gameSummaryDbRepository.findAll()).thenReturn(rows);

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertEquals(9, stats.size());
        assertEquals(1, statsFor(stats, "Britons").getWins());
        assertEquals(3, statsFor(stats, "Britons").getGamesPlayed());
        assertEquals(0.333, statsFor(stats, "Britons").getWinRate(), 0.0001);
        assertEquals(1, statsFor(stats, "Germans").getWins());
        assertEquals(2, statsFor(stats, "Germans").getGamesPlayed());
        assertEquals(0.5, statsFor(stats, "Germans").getWinRate(), 0.0001);
        assertEquals(1, statsFor(stats, "Franks").getWins());
        assertEquals(2, statsFor(stats, "Franks").getGamesPlayed());
        assertEquals(0.5, statsFor(stats, "Franks").getWinRate(), 0.0001);
        assertEquals(2, statsFor(stats, "Huns").getWins());
        assertEquals(3, statsFor(stats, "Huns").getGamesPlayed());
        assertEquals(0.667, statsFor(stats, "Huns").getWinRate(), 0.0001);
        assertEquals(2, statsFor(stats, "Ottomans").getWins());
        assertEquals(3, statsFor(stats, "Ottomans").getGamesPlayed());
        assertEquals(0.667, statsFor(stats, "Ottomans").getWinRate(), 0.0001);
        assertEquals(0.5, statsFor(stats, "Czechs").getWinRate(), 0.0001);
        assertEquals(1, statsFor(stats, "Aztecs").getWins());
        assertEquals(1, statsFor(stats, "Aztecs").getGamesPlayed());
        assertEquals(1.0, statsFor(stats, "Aztecs").getWinRate(), 0.0001);
        assertEquals(0.0, statsFor(stats, "Mongols").getWinRate(), 0.0001);
        assertEquals(0.0, statsFor(stats, "Saxons").getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_Rounding_SpecExample_7Of12() throws Exception {
        // given: Russians win 7 of 12 games (7/12 = 0.58333... -> 0.583)
        final List<GameSummaryDao> rows = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            rows.add(statsDao("g" + i, winLoseRow("Russians", "FillerW" + i)));
        }
        for (int i = 8; i <= 12; i++) {
            rows.add(statsDao("g" + i, winLoseRow("FillerL" + i, "Russians")));
        }
        when(gameSummaryDbRepository.findAll()).thenReturn(rows);

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        final CivilizationStatsDto russians = statsFor(stats, "Russians");
        assertEquals(12, russians.getGamesPlayed());
        assertEquals(7, russians.getWins());
        assertEquals(0.583, russians.getWinRate(), 0.0001);
    }

    @Test
    public void testGetCivilizationStats_Ordering_WinsDesc_GamesDesc_CivAsc() throws Exception {
        // given
        final List<GameSummaryDao> rows = new ArrayList<>();
        rows.add(statsDao("g1", winLoseRow("Huns", "Mongols")));
        rows.add(statsDao("g2", winLoseRow("Britons", "Saxons")));
        rows.add(statsDao("g3", winLoseRow("Huns", "Germans")));
        rows.add(statsDao("g4", winLoseRow("Britons", "Mongols")));
        rows.add(statsDao("g5", winLoseRow("Huns", "Franks")));
        rows.add(statsDao("g6", winLoseRow("Aztecs", "Mongols")));
        when(gameSummaryDbRepository.findAll()).thenReturn(rows);

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        // Huns 3w/3g, Britons 2w/2g, Aztecs 1w/1g,
        // Mongols 0w/3g, Franks 0w/1g, Germans 0w/1g, Saxons 0w/1g
        assertEquals(List.of("Huns", "Britons", "Aztecs", "Mongols", "Franks", "Germans", "Saxons"),
            stats.stream().map(CivilizationStatsDto::getCivilization).toList());
        assertEquals(3, statsFor(stats, "Mongols").getGamesPlayed());
        assertEquals(1, statsFor(stats, "Saxons").getGamesPlayed());
        assertEquals(1, statsFor(stats, "Germans").getGamesPlayed());
        assertEquals(1, statsFor(stats, "Franks").getGamesPlayed());
    }

    @Test
    public void testGetCivilizationStats_NullLeaderboard_UsesFindAll() {
        // given
        when(gameSummaryDbRepository.findAll()).thenReturn(Collections.emptyList());

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats(null);

        // then
        assertNotNull(stats);
        verify(gameSummaryDbRepository).findAll();
        verify(gameSummaryDbRepository, never()).findByLeaderboard(anyString());
    }

    @Test
    public void testGetCivilizationStats_LeaderboardPresent_UsesFindByLeaderboard() {
        // given
        when(gameSummaryDbRepository.findByLeaderboard("rm_1v1")).thenReturn(Collections.emptyList());

        // when
        final List<CivilizationStatsDto> stats = gameSummaryService.getCivilizationStats("rm_1v1");

        // then
        assertNotNull(stats);
        verify(gameSummaryDbRepository).findByLeaderboard("rm_1v1");
        verify(gameSummaryDbRepository, never()).findAll();
    }
}
