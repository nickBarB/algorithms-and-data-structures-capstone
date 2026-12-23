import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.util.GameSpeedUtil;
import programs.GeneratePresetImpl;
import programs.SimulateBattleImpl;
import programs.SuitableForAttackUnitsFinderImpl;
import programs.UnitTargetPathFinderImpl;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

public class HeroesAlgorithmsTest {
    private static Unit unit(String name, String type, int hp, int atk, int cost, int x, int y) {
        return new Unit(name, type, hp, atk, cost, "Close combat",
                new HashMap<>(), new HashMap<>(), x, y);
    }

    private static int shortestDistanceBfs(int sx, int sy, int gx, int gy, boolean[][] blocked) {
        int width = blocked.length;
        int height = blocked[0].length;
        int[][] distance = new int[width][height];
        for (int[] column : distance) {
            Arrays.fill(column, -1);
        }
        ArrayDeque<Edge> queue = new ArrayDeque<>();
        distance[sx][sy] = 0;
        queue.add(new Edge(sx, sy));
        while (!queue.isEmpty()) {
            Edge cell = queue.remove();
            int x = cell.getX();
            int y = cell.getY();
            if (x == gx && y == gy) {
                return distance[x][y];
            }
            for (int nx = Math.max(0, x - 1); nx <= Math.min(width - 1, x + 1); nx++) {
                for (int ny = Math.max(0, y - 1); ny <= Math.min(height - 1, y + 1); ny++) {
                    if (!blocked[nx][ny] && distance[nx][ny] == -1) {
                        distance[nx][ny] = distance[x][y] + 1;
                        queue.add(new Edge(nx, ny));
                    }
                }
            }
        }
        return -1;
    }

    private static void testSuitable() {
        SuitableForAttackUnitsFinderImpl targetFinder = new SuitableForAttackUnitsFinderImpl();
        Unit a0 = unit("a0", "A", 10, 1, 1, 0, 0);
        Unit a1 = unit("a1", "A", 10, 1, 1, 0, 1);
        Unit b0 = unit("b0", "B", 10, 1, 1, 1, 0);
        Unit c0 = unit("c0", "C", 10, 1, 1, 2, 0);
        Unit c1 = unit("c1", "C", 10, 1, 1, 2, 1);
        Unit deadC = unit("deadC", "C", 10, 1, 1, 2, 2);
        deadC.setAlive(false);
        Unit c2deadBlocker = unit("c2d", "C", 10, 1, 1, 2, 3);
        c2deadBlocker.setAlive(false);
        Unit a3 = unit("a3", "A", 10, 1, 1, 0, 3);
        Unit b3 = unit("b3", "B", 10, 1, 1, 1, 3);
        b3.setAlive(false);

        List<List<Unit>> leftRows = List.of(
                List.of(a0, a1, a3),
                List.of(b0, b3),
                List.of(c0, c1, deadC, c2deadBlocker)
        );
        Set<Unit> left = new HashSet<>(targetFinder.getSuitableUnits(leftRows, true));
        Set<Unit> expLeft = new HashSet<>(List.of(c0, c1, a1, a3));
        check("suitable left", left.equals(expLeft), left + " != " + expLeft);

        // Правую армию атакуют слева, столбцы идут от x = 24 до x = 26.
        Unit r24y0 = unit("r24y0", "A", 10, 1, 1, 24, 0);
        Unit r25y0 = unit("r25y0", "A", 10, 1, 1, 25, 0);
        Unit r26y0 = unit("r26y0", "A", 10, 1, 1, 26, 0);
        Unit r24y1 = unit("r24y1", "A", 10, 1, 1, 24, 1);
        Unit r26y2 = unit("r26y2", "A", 10, 1, 1, 26, 2);
        List<List<Unit>> rightRows = List.of(
                List.of(r24y0, r24y1),
                List.of(r25y0),
                List.of(r26y0, r26y2)
        );
        Set<Unit> right = new HashSet<>(targetFinder.getSuitableUnits(rightRows, false));
        Set<Unit> expRight = new HashSet<>(List.of(r24y0, r24y1, r26y2));
        check("suitable right", right.equals(expRight), right + " != " + expRight);

        List<List<Unit>> empty = List.of(List.of(), List.of(), List.of());
        check("suitable empty", targetFinder.getSuitableUnits(empty, true).isEmpty(), "not empty");
        check("suitable null", targetFinder.getSuitableUnits(null, true).isEmpty(), "not empty");
        List<List<Unit>> gap = Arrays.asList(List.of(a0), null, List.of(c0));
        check("empty middle column", targetFinder.getSuitableUnits(gap, true).containsAll(List.of(a0, c0)), "blocked");
        check("only dead", targetFinder.getSuitableUnits(List.of(List.of(deadC)), true).isEmpty(), "dead target");

        Unit back = unit("back", "A", 10, 1, 1, 0, 20);
        Unit front = unit("front", "A", 10, 1, 1, 1, 20);
        List<List<Unit>> edge = List.of(List.of(back), List.of(front), List.of());
        check("last row", targetFinder.getSuitableUnits(edge, true).equals(List.of(front)), "wrong target");
    }

    private static void testGenerate() {
        List<Unit> available = new ArrayList<>(List.of(
                unit("Knight", "Knight", 30, 5, 50, 0, 0),
                unit("Swordsman", "Swordsman", 20, 4, 40, 0, 0),
                unit("Pikeman", "Pikeman", 15, 3, 30, 0, 0),
                unit("Archer", "Archer", 10, 2, 20, 0, 0)
        ));
        List<Unit> snapshot = new ArrayList<>(available);
        Army army = new GeneratePresetImpl().generate(available, 1500);
        int totalCost = 0, totalAttack = 0, totalHealth = 0;
        Map<String, Integer> counts = new HashMap<>();
        Set<String> coords = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Unit unit : army.getUnits()) {
            totalCost += unit.getCost();
            totalAttack += unit.getBaseAttack();
            totalHealth += unit.getHealth();
            counts.merge(unit.getUnitType(), 1, Integer::sum);
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            check("coord unique", coords.add(x + "," + y), "duplicate position");
            check("coord bounds", x >= 0 && x <= 2 && y >= 0 && y < 21, "bad position " + x + "," + y);
            check("name unique", names.add(unit.getName()), "dup name " + unit.getName());
            check("name format", unit.getName().matches(unit.getUnitType() + " \\d+"), "bad name " + unit.getName());
        }
        check("generate cost <= 1500", totalCost <= 1500, "cost " + totalCost);
        check("generate points", army.getPoints() == totalCost, "points " + army.getPoints() + " vs " + totalCost);
        check("generate stats", totalAttack == 150 && totalHealth == 805,
                "atk=" + totalAttack + " hp=" + totalHealth);
        check("generate input intact", available.equals(snapshot), "input mutated");
        Map<String, Integer> expected = Map.of("Knight", 11, "Swordsman", 11, "Pikeman", 11, "Archer", 9);
        check("generate standard counts", counts.equals(expected), "counts=" + counts);

        Army all = new GeneratePresetImpl().generate(available, 1_000_000);
        check("generate all 44", all.getUnits().size() == 44, "size=" + all.getUnits().size());
        Unit strong = unit("Str", "Strong", 1, 100, 10, 0, 0);
        Unit tank = unit("Tank", "Tank", 100, 1, 10, 0, 0);
        Army eff = new GeneratePresetImpl().generate(List.of(tank, strong), 25);
        List<String> types = eff.getUnits().stream().map(Unit::getUnitType).toList();
        check("ratio greedy", types.equals(List.of("Strong", "Strong")), "wrong choice " + types);
        Army empty = new GeneratePresetImpl().generate(null, 1500);
        check("generate null", empty != null && empty.getUnits().isEmpty() && empty.getPoints() == 0, "bad null");
    }

    private static void testEfficiencyAndBudget() {
        GeneratePresetImpl generator = new GeneratePresetImpl();
        Unit weak = unit("Weak", "Weak", 10, 1, 10, 0, 0);
        Unit invalid = unit("Invalid", "Invalid", 0, 0, 0, 0, 0);
        Unit strong = unit("Strong", "Strong", 10, 5, 10, 0, 0);
        Army army = generator.generate(List.of(weak, invalid, strong), 10);
        check("skip zero cost", army.getUnits().get(0).getUnitType().equals("Strong"), "wrong priority");

        Unit tank = unit("Tank", "Tank", 30, 2, 20, 0, 0);
        Army tie = generator.generate(List.of(weak, tank), 20);
        check("health per point", tie.getUnits().get(0).getUnitType().equals("Tank"), "wrong tie break");
        check("small budget", generator.generate(List.of(weak), 9).getUnits().isEmpty(), "over budget");
        check("empty types", generator.generate(List.of(), 100).getUnits().isEmpty(), "nonempty army");
        check("duplicate type", generator.generate(List.of(weak, weak), 500).getUnits().size() == 11, "limit");

        List<Unit> types = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            types.add(unit("T" + i, "T" + i, 1, 1, 1, 0, 0));
        }
        Army full = generator.generate(types, 100);
        check("placement limit", full.getUnits().size() == 63 && full.getPoints() == 63, "overfull");
    }

    private static void testIndependentBonuses() {
        Unit prototype = unit("Knight", "Knight", 30, 5, 50, 0, 0);
        prototype.getAttackBonuses().put("Archer", 1.5);
        prototype.getDefenceBonuses().put("Pikeman", 0.5);
        List<Unit> units = new GeneratePresetImpl().generate(List.of(prototype), 100).getUnits();
        units.get(0).getAttackBonuses().clear();
        units.get(0).getDefenceBonuses().clear();
        for (Unit unit : List.of(prototype, units.get(1))) {
            check("attack bonuses", unit.getAttackBonuses().equals(Map.of("Archer", 1.5)), unit.getName());
            check("defence bonuses", unit.getDefenceBonuses().equals(Map.of("Pikeman", 0.5)), unit.getName());
        }
    }

    private static void testPath() {
        UnitTargetPathFinderImpl pathFinder = new UnitTargetPathFinderImpl();
        Unit atk = unit("atk", "A", 10, 1, 1, 1, 2);
        Unit tgt = unit("tgt", "B", 10, 1, 1, 0, 0);
        List<Edge> path = pathFinder.getTargetPath(atk, tgt, List.of(atk, tgt));
        check("path len no obs", path.size() == 3, "len " + path.size());
        check("path starts/ends", sameCell(path.get(0), 1, 2) && sameCell(path.get(2), 0, 0), "bad endpoints");

        Unit outside = unit("outside", "A", 10, 1, 1, 27, 20);
        check("out of bounds", pathFinder.getTargetPath(atk, outside, List.of()).isEmpty(), "invalid goal");
        Unit corner = unit("corner", "A", 10, 1, 1, 26, 20);
        List<Edge> across = pathFinder.getTargetPath(corner, tgt, List.of());
        check("maximum distance", across.size() == 27, "length " + across.size());

        // Сплошная стена без проходов.
        List<Unit> wall = new ArrayList<>();
        for (int y = 0; y < 21; y++) {
            wall.add(unit("w" + y, "W", 10, 1, 1, 10, y));
        }
        Unit atkRight = unit("atkRight", "A", 10, 1, 1, 12, 2);
        wall.add(atkRight);
        wall.add(tgt);
        List<Edge> none = pathFinder.getTargetPath(atkRight, tgt, wall);
        check("path unreachable", none.isEmpty(), "expected empty got " + none.size());

        // Мёртвые юниты и копия атакующего не перекрывают путь.
        Unit dead = unit("dead", "D", 10, 1, 1, 1, 1);
        dead.setAlive(false);
        Unit sameAsStart = unit("startDup", "D", 10, 1, 1, 1, 2);
        List<Edge> path2 = pathFinder.getTargetPath(atk, tgt, List.of(atk, tgt, dead, sameAsStart));
        check("path ignore dead/start", path2.size() == 3, "len " + path2.size());

        Unit same = unit("same", "A", 10, 1, 1, 2, 2);
        List<Edge> single = pathFinder.getTargetPath(same, unit("s2", "B", 10, 1, 1, 2, 2), List.of(same));
        check("same cell path", single.size() == 1 && sameCell(single.get(0), 2, 2), "same cell");
    }

    private static void testRandomPathsAgainstBfs() {
        UnitTargetPathFinderImpl pathFinder = new UnitTargetPathFinderImpl();
        Random rnd = new Random(42);
        for (int iter = 0; iter < 300; iter++) {
            boolean[][] blocked = new boolean[27][21];
            List<Unit> units = new ArrayList<>();
            int sx = rnd.nextInt(27), sy = rnd.nextInt(21);
            int gx = rnd.nextInt(27), gy = rnd.nextInt(21);
            for (int k = 0; k < 150; k++) {
                int x = rnd.nextInt(27), y = rnd.nextInt(21);
                if ((x == sx && y == sy) || (x == gx && y == gy)) continue;
                if (!blocked[x][y]) {
                    blocked[x][y] = true;
                    units.add(unit("o" + k, "O", 10, 1, 1, x, y));
                }
            }
            Unit a = unit("a", "A", 10, 1, 1, sx, sy);
            Unit g = unit("g", "B", 10, 1, 1, gx, gy);
            units.add(a);
            units.add(g);
            List<Edge> path = pathFinder.getTargetPath(a, g, units);
            int expectedSteps = shortestDistanceBfs(sx, sy, gx, gy, blocked);
            if (expectedSteps < 0) {
                check("random unreachable", path.isEmpty(), "iter " + iter);
                continue;
            }
            check("random length", path.size() == expectedSteps + 1,
                    "iter " + iter + " len " + path.size() + " expected " + (expectedSteps + 1));
            check("random start", sameCell(path.get(0), sx, sy), "iter " + iter);
            check("random goal", sameCell(path.get(expectedSteps), gx, gy), "iter " + iter);
            for (int i = 0; i < path.size(); i++) {
                int x = path.get(i).getX();
                int y = path.get(i).getY();
                check("path in bounds", x >= 0 && x < 27 && y >= 0 && y < 21, "iter " + iter);
                check("path avoids blocked", !blocked[x][y], "blocked cell at " + i);
                if (i > 0) {
                    Edge prev = path.get(i - 1);
                    int step = Math.max(Math.abs(x - prev.getX()), Math.abs(y - prev.getY()));
                    check("path step", step == 1, "iter " + iter);
                }
            }
        }
    }

    private static boolean sameCell(Edge edge, int x, int y) {
        return edge.getX() == x && edge.getY() == y;
    }

    private static void check(String name, boolean ok, String msg) {
        if (!ok) {
            throw new AssertionError(name + ": " + msg);
        }
    }

    private static Army army(Unit... units) {
        Army army = new Army();
        army.getUnits().addAll(List.of(units));
        return army;
    }

    private static void onAttack(Unit unit, Army allies, Army enemies, Supplier<Unit> action) {
        unit.setProgram(new Program(unit, allies, enemies, new GameSpeedUtil(0)) {
            @Override
            public Unit attack() {
                return action.get();
            }
        });
    }

    private static Unit kill(Unit victim) {
        victim.setAlive(false);
        return victim;
    }

    private static void mustNotAttack(Unit unit, Army allies, Army enemies) {
        onAttack(unit, allies, enemies, () -> {
            throw new AssertionError("Unexpected turn for " + unit.getName());
        });
    }

    private static List<String> battleLog(Army player, Army computer) throws Exception {
        List<String> log = new ArrayList<>();
        SimulateBattleImpl simulation = new SimulateBattleImpl();
        Field field = SimulateBattleImpl.class.getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(simulation, (PrintBattleLog) (attacker, target) ->
                log.add(attacker.getName() + "->" + (target == null ? "null" : target.getName())));
        simulation.simulate(player, computer);
        return log;
    }

    private static void testSkipKilledUnits() throws Exception {
        Unit p1 = unit("P1", "A", 10, 10, 1, 24, 0);
        Unit p2 = unit("P2", "A", 10, 9, 1, 24, 1);
        Unit c1 = unit("C1", "B", 10, 8, 1, 2, 0);
        Unit c2 = unit("C2", "B", 10, 7, 1, 2, 1);
        Army player = army(p2, p1);
        Army computer = army(c2, c1);
        onAttack(p1, player, computer, () -> kill(c1.isAlive() ? c1 : c2));
        mustNotAttack(p2, player, computer);
        mustNotAttack(c1, computer, player);
        onAttack(c2, computer, player, () -> kill(p2));

        List<String> log = battleLog(player, computer);
        check("skip killed units", log.equals(List.of("P1->C1", "C2->P2", "P1->C2")), log.toString());
    }

    private static void testLastOpponent() throws Exception {
        Unit a1 = unit("A1", "A", 10, 100, 1, 24, 0);
        Unit a2 = unit("A2", "A", 10, 1, 1, 24, 1);
        Unit b = unit("B", "B", 10, 1, 1, 2, 0);
        Army player = army(a2, a1);
        Army computer = army(b);
        onAttack(a1, player, computer, () -> kill(b));
        mustNotAttack(a2, player, computer);
        mustNotAttack(b, computer, player);

        List<String> log = battleLog(player, computer);
        check("stop after last kill", log.equals(List.of("A1->B")), log.toString());
        check("empty army", battleLog(army(a2), army()).isEmpty(), "unexpected turn");
    }

    private static void testRemainingTurns() throws Exception {
        Unit a = unit("A", "A", 10, 1, 1, 24, 0);
        Unit b = unit("B", "B", 10, 2, 1, 2, 0);
        Unit c = unit("C", "C", 10, 1, 1, 2, 1);
        Army player = army(a);
        Army computer = army(c, b);
        onAttack(a, player, computer, () -> null);
        onAttack(b, computer, player, () -> null);
        onAttack(c, computer, player, () -> kill(a));

        List<String> log = battleLog(player, computer);
        check("remaining turns", log.equals(List.of("A->null", "B->null", "C->A")), log.toString());
    }

    private static void testRecoveryAndSimultaneousDeaths() throws Exception {
        Unit a = unit("A", "A", 10, 1, 1, 24, 0);
        Unit b = unit("B", "B", 10, 1, 1, 2, 0);
        Army player = army(a);
        Army computer = army(b);
        int[] turns = {0};
        onAttack(a, player, computer, () -> {
            if (++turns[0] == 1) {
                return null;
            }
            kill(a);
            return kill(b);
        });
        onAttack(b, computer, player, () -> null);

        List<String> log = battleLog(player, computer);
        check("retry idle round", log.equals(List.of("A->null", "B->null", "A->B")), log.toString());
        check("simultaneous deaths", !a.isAlive() && !b.isAlive(), "survivor");
    }

    private static void testNoTargets() throws Exception {
        Unit a = unit("A", "A", 10, 1, 1, 24, 0);
        Unit b = unit("B", "B", 10, 1, 1, 2, 0);
        Army player = army(a);
        Army computer = army(b);
        int[] attempts = {0};
        onAttack(a, player, computer, () -> {
            check("stalemate", ++attempts[0] <= 3, "simulation did not stop");
            return null;
        });
        onAttack(b, computer, player, () -> null);

        List<String> log = battleLog(player, computer);
        check("no targets", log.size() == 6 && a.isAlive() && b.isAlive(), log.toString());
    }

    private static void testDamageResetsIdleRounds() throws Exception {
        Unit a = unit("A", "A", 10, 1, 1, 24, 0);
        Unit b = unit("B", "B", 3, 1, 1, 2, 0);
        Army player = army(a);
        Army computer = army(b);
        int[] turns = {0};
        onAttack(a, player, computer, () -> {
            if (++turns[0] % 3 != 0) {
                return null;
            }
            b.setHealth(b.getHealth() - 1);
            return b.getHealth() == 0 ? kill(b) : b;
        });
        onAttack(b, computer, player, () -> null);

        List<String> log = battleLog(player, computer);
        check("damage resets idle rounds", !b.isAlive() && log.size() == 17, log.toString());
    }

    private static void testLargeBattle() throws InterruptedException {
        // Нагрузка на порядок ходов без поиска пути и задержек визуализации.
        int size = 10_000;
        Army player = army();
        Army computer = army();
        int[] replies = {0};
        for (int i = 0; i < size; i++) {
            Unit a = unit("A" + i, "A", 1, 1, 1, 24, 0);
            Unit b = unit("B" + i, "B", 1, 1, 1, 2, 0);
            player.getUnits().add(a);
            computer.getUnits().add(b);
            onAttack(a, player, computer, () -> kill(b));
            onAttack(b, computer, player, () -> {
                replies[0]++;
                return null;
            });
        }
        new SimulateBattleImpl().simulate(player, computer);
        check("large battle", computer.getUnits().stream().noneMatch(Unit::isAlive), "survivors");
        check("large battle order", replies[0] == size - 1, "replies=" + replies[0]);
    }

    public static void main(String[] args) throws Exception {
        testSuitable();
        System.out.println("Suitable OK");
        testGenerate();
        testIndependentBonuses();
        testEfficiencyAndBudget();
        System.out.println("Generate OK");
        testPath();
        testRandomPathsAgainstBfs();
        System.out.println("Path OK");
        testSkipKilledUnits();
        testLastOpponent();
        testRemainingTurns();
        testRecoveryAndSimultaneousDeaths();
        testDamageResetsIdleRounds();
        testLargeBattle();
        testNoTargets();
        System.out.println("Simulate OK");
        System.out.println("ALL TESTS PASSED");
    }
}
