package org.example;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/**
 * Проводит многопоточный турнир между стратегиями ботов
 * и экспортирует агрегированную и детальную статистику в JSON.
 */
public class TournamentRunner {

    public static class StrategyStats {
        public final String strategyName;
        public int seatsPlayed = 0;
        public int wins = 0;
        public long totalScoreSum = 0;
        public int minScore = Integer.MAX_VALUE;
        public int maxScore = Integer.MIN_VALUE;
        public double winRatePercent = 0.0;
        public double averageScore = 0.0;

        public StrategyStats(String strategyName) {
            this.strategyName = strategyName;
        }

        public void recordGame(int score, boolean isWinner) {
            seatsPlayed++;
            if (isWinner) {
                wins++;
            }
            totalScoreSum += score;
            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);
            winRatePercent = Math.round((wins * 10000.0) / seatsPlayed) / 100.0;
            averageScore = Math.round(((double) totalScoreSum / seatsPlayed) * 100.0) / 100.0;
        }
    }

    public static class PlayerMatchResult {
        public final int seat;
        public final String name;
        public final String strategy;
        public final int score;
        public final boolean winner;

        public PlayerMatchResult(int seat, String name, String strategy, int score, boolean winner) {
            this.seat = seat;
            this.name = name;
            this.strategy = strategy;
            this.score = score;
            this.winner = winner;
        }
    }

    public static class MatchRecord {
        public final int gameNumber;
        public final long seed;
        public final int roundsPlayed;
        public final List<PlayerMatchResult> players;

        public MatchRecord(int gameNumber, long seed, int roundsPlayed, List<PlayerMatchResult> players) {
            this.gameNumber = gameNumber;
            this.seed = seed;
            this.roundsPlayed = roundsPlayed;
            this.players = players;
        }
    }

    public static class TournamentReport {
        public final int totalGames;
        public final long baseSeed;
        public final int threadsUsed;
        public final long executionTimeMs;
        public final List<StrategyStats> strategies;
        public final List<MatchRecord> games;

        public TournamentReport(
                int totalGames,
                long baseSeed,
                int threadsUsed,
                long executionTimeMs,
                List<StrategyStats> strategies,
                List<MatchRecord> games) {
            this.totalGames = totalGames;
            this.baseSeed = baseSeed;
            this.threadsUsed = threadsUsed;
            this.executionTimeMs = executionTimeMs;
            this.strategies = strategies;
            this.games = games;
        }
    }

    /**
     * Запускает турнир в многопоточном режиме и сохраняет отчёт в JSON.
     *
     * @param gamesCount     количество партий в турнире
     * @param baseSeed       базовое зерно генератора
     * @param jsonOutputPath путь для сохранения JSON-отчёта
     * @return объект с итоговым отчётом турнира
     */
    public static TournamentReport runTournament(int gamesCount, long baseSeed, Path jsonOutputPath) {
        long startTime = System.currentTimeMillis();
        int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        ExecutorService executor = Executors.newFixedThreadPool(threads);

        try {
            List<Callable<MatchRecord>> tasks = new ArrayList<>(gamesCount);
            for (int g = 0; g < gamesCount; g++) {
                final int gameIndex = g;
                final long gameSeed = baseSeed + g;
                tasks.add(() -> simulateSingleMatch(gameIndex + 1, gameSeed));
            }

            List<Future<MatchRecord>> futures = executor.invokeAll(tasks);
            List<MatchRecord> matchRecords = new ArrayList<>(gamesCount);
            Map<String, StrategyStats> statsMap = new LinkedHashMap<>();

            for (Future<MatchRecord> future : futures) {
                MatchRecord match = future.get();
                matchRecords.add(match);

                for (PlayerMatchResult pr : match.players) {
                    statsMap.computeIfAbsent(pr.strategy, StrategyStats::new)
                            .recordGame(pr.score, pr.winner);
                }
            }

            long elapsedMs = System.currentTimeMillis() - startTime;
            TournamentReport report = new TournamentReport(
                    gamesCount,
                    baseSeed,
                    threads,
                    elapsedMs,
                    new ArrayList<>(statsMap.values()),
                    matchRecords
            );

            if (jsonOutputPath != null) {
                Gson gson = new GsonBuilder().setPrettyPrinting().create();
                Files.writeString(jsonOutputPath, gson.toJson(report));
                System.out.printf("Турнир на %d партий завершён за %d мс (потоков: %d).%n",
                        gamesCount, elapsedMs, threads);
                System.out.println("JSON-отчёт сохранён в: " + jsonOutputPath.toAbsolutePath());
            }

            return report;
        } catch (InterruptedException | ExecutionException | IOException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Ошибка при выполнении турнира: " + e.getMessage(), e);
        } finally {
            executor.shutdown();
        }
    }

    private static MatchRecord simulateSingleMatch(int gameNumber, long gameSeed) {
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

        return new MatchRecord(gameNumber, gameSeed, roundsPlayed, playerResults);
    }
}
