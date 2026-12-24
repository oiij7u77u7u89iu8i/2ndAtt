package org.example;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Запускает турнир между ботами и экспортирует в JSON как сводку по стратегиям,
 * так и детальную статистику по каждой отдельной партии.
 */
public class TournamentRunner {

    public static class StrategyStats {
        public final String strategyName;
        public int seatsPlayed = 0;
        public int wins = 0;
        public int moonShots = 0;
        public long totalScoreSum = 0;
        public int minScore = Integer.MAX_VALUE;
        public int maxScore = Integer.MIN_VALUE;

        public StrategyStats(String strategyName) {
            this.strategyName = strategyName;
        }

        public void recordGame(int score, boolean isWinner, int playerMoonShots) {
            seatsPlayed++;
            if (isWinner) {
                wins++;
            }
            moonShots += playerMoonShots;
            totalScoreSum += score;
            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);
        }

        public double getWinRate() {
            return seatsPlayed == 0 ? 0.0 : (wins * 100.0) / seatsPlayed;
        }

        public double getAverageScore() {
            return seatsPlayed == 0 ? 0.0 : (double) totalScoreSum / seatsPlayed;
        }
    }

    public static class PlayerMatchResult {
        public final int seat;
        public final String playerName;
        public final String strategyName;
        public final int score;
        public final boolean winner;

        public PlayerMatchResult(int seat, String playerName, String strategyName, int score, boolean winner) {
            this.seat = seat;
            this.playerName = playerName;
            this.strategyName = strategyName;
            this.score = score;
            this.winner = winner;
        }
    }

    public static class MatchRecord {
        public final int gameNumber;
        public final long seed;
        public final int roundsPlayed;
        public final int moonShotsCount;
        public final List<PlayerMatchResult> results;

        public MatchRecord(int gameNumber, long seed, int roundsPlayed, int moonShotsCount, List<PlayerMatchResult> results) {
            this.gameNumber = gameNumber;
            this.seed = seed;
            this.roundsPlayed = roundsPlayed;
            this.moonShotsCount = moonShotsCount;
            this.results = results;
        }
    }

    public static void runTournament(int gamesCount, long baseSeed, Path jsonOutputPath) {
        Map<String, StrategyStats> statsMap = new LinkedHashMap<>();
        List<MatchRecord> matchRecords = new ArrayList<>(gamesCount);
        long startTime = System.currentTimeMillis();

        for (int g = 0; g < gamesCount; g++) {
            long gameSeed = baseSeed + g;
            Random random = new Random(gameSeed);

            List<BotStrategy> strategies = List.of(
                    new SmartTrackerBotStrategy(),
                    new RandomBotStrategy(random),
                    new SmartTrackerBotStrategy(),
                    new RandomBotStrategy(random)
            );

            List<String> names = List.of("Smart-1", "Random-1", "Smart-2", "Random-2");
            HeartsGame game = new HeartsGame(names, gameSeed);
            CardTracker tracker = new CardTracker();

            while (game.getPhase() != GamePhase.GAME_OVER) {
                tracker.updateFromGame(game);

                if (game.getPhase() == GamePhase.PASSING) {
                    for (int i = 0; i < 4; i++) {
                        Player p = game.getPlayers().get(i);
                        List<Card> toPass = strategies.get(i).chooseCardsToPass(p, game, tracker);
                        game.passCards(i, toPass);
                    }
                } else if (game.getPhase() == GamePhase.PLAYING) {
                    int idx = game.getCurrentPlayerIndex();
                    Player p = game.getPlayers().get(idx);
                    List<Card> valid = game.getValidMoves(idx);
                    Card move = strategies.get(idx).chooseCardToPlay(p, game, valid, tracker);
                    game.playCard(idx, move);
                }
            }

            int roundsPlayed = (int) game.getEventLog().stream()
                    .filter(e -> e.type() == EventType.ROUND_STARTED)
                    .count();

            int bestScore = game.getPlayers().stream()
                    .mapToInt(Player::getTotalScore)
                    .min()
                    .orElse(0);

            List<PlayerMatchResult> playerResults = new ArrayList<>(4);

            for (int i = 0; i < 4; i++) {
                Player p = game.getPlayers().get(i);
                String stratName = strategies.get(i).getName();
                boolean isWinner = p.getTotalScore() == bestScore;

                

                playerResults.add(new PlayerMatchResult(
                        i + 1,
                        p.getName(),
                        stratName,
                        p.getTotalScore(),
                        isWinner
                ));
            }

            matchRecords.add(new MatchRecord(
                    g + 1,
                    gameSeed,
                    roundsPlayed,
                    moonEvents.size(),
                    playerResults
            ));
        }

        long elapsedMs = System.currentTimeMillis() - startTime;
        String json = buildFullJsonReport(gamesCount, baseSeed, elapsedMs, statsMap, matchRecords);

        try {
            Files.writeString(jsonOutputPath, json);
            System.out.println("Турнир на " + gamesCount + " партий завершён за " + elapsedMs + " мс.");
            System.out.println("Полный JSON-отчёт сохранён в: " + jsonOutputPath.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("Не удалось записать JSON-файл: " + e.getMessage());
        }
    }

    private static String buildFullJsonReport(
            int gamesCount,
            long baseSeed,
            long elapsedMs,
            Map<String, StrategyStats> statsMap,
            List<MatchRecord> matchRecords) {

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");

        // 1. Общая сводка турнира
        sb.append("  \"tournamentSummary\": {\n");
        sb.append("    \"totalGames\": ").append(gamesCount).append(",\n");
        sb.append("    \"baseSeed\": ").append(baseSeed).append(",\n");
        sb.append("    \"executionTimeMs\": ").append(elapsedMs).append("\n");
        sb.append("  },\n");

        // 2. Агрегированная статистика по стратегиям
        sb.append("  \"strategies\": [\n");
        int stratIndex = 0;
        for (StrategyStats s : statsMap.values()) {
            sb.append("    {\n");
            sb.append("      \"name\": \"").append(escapeJson(s.strategyName)).append("\",\n");
            sb.append("      \"seatsPlayed\": ").append(s.seatsPlayed).append(",\n");
            sb.append("      \"wins\": ").append(s.wins).append(",\n");
            sb.append("      \"moonShots\": ").append(s.moonShots).append(",\n");
            sb.append(String.format(Locale.US, "      \"winRatePercent\": %.2f,\n", s.getWinRate()));
            sb.append(String.format(Locale.US, "      \"averageScore\": %.2f,\n", s.getAverageScore()));
            sb.append("      \"minScore\": ").append(s.minScore).append(",\n");
            sb.append("      \"maxScore\": ").append(s.maxScore).append("\n");
            sb.append("    }").append(++stratIndex < statsMap.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        // 3. Детали по каждой из 1000 партий
        sb.append("  \"games\": [\n");
        for (int m = 0; m < matchRecords.size(); m++) {
            MatchRecord match = matchRecords.get(m);
            sb.append("    {\n");
            sb.append("      \"gameNumber\": ").append(match.gameNumber).append(",\n");
            sb.append("      \"seed\": ").append(match.seed).append(",\n");
            sb.append("      \"roundsPlayed\": ").append(match.roundsPlayed).append(",\n");
            sb.append("      \"moonShotsCount\": ").append(match.moonShotsCount).append(",\n");
            sb.append("      \"players\": [\n");

            for (int p = 0; p < match.results.size(); p++) {
                PlayerMatchResult r = match.results.get(p);
                sb.append("        {\n");
                sb.append("          \"seat\": ").append(r.seat).append(",\n");
                sb.append("          \"name\": \"").append(escapeJson(r.playerName)).append("\",\n");
                sb.append("          \"strategy\": \"").append(escapeJson(r.strategyName)).append("\",\n");
                sb.append("          \"score\": ").append(r.score).append(",\n");
                sb.append("          \"winner\": ").append(r.winner).append("\n");
                sb.append("        }").append(p < match.results.size() - 1 ? "," : "").append("\n");
            }

            sb.append("      ]\n");
            sb.append("    }").append(m < matchRecords.size() - 1 ? "," : "").append("\n");
        }
        sb.append("  ]\n");

        sb.append("}\n");
        return sb.toString();
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
