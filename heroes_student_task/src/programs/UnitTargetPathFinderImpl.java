package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import static programs.Battlefield.HEIGHT;
import static programs.Battlefield.WIDTH;

public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {

    private static final int INFINITY = Integer.MAX_VALUE;

    // Ходы по восьми направлениям: сначала ортогональные, затем диагональные.
    private static final int[][] DIRECTIONS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {1, 1}, {-1, 1}, {1, -1}
    };

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        if (attackUnit == null || targetUnit == null) {
            return new ArrayList<>();
        }

        int startX = attackUnit.getxCoordinate();
        int startY = attackUnit.getyCoordinate();
        int goalX = targetUnit.getxCoordinate();
        int goalY = targetUnit.getyCoordinate();

        if (!isInBounds(startX, startY) || !isInBounds(goalX, goalY)) {
            return new ArrayList<>();
        }
        if (startX == goalX && startY == goalY) {
            List<Edge> singlePointPath = new ArrayList<>(1);
            singlePointPath.add(new Edge(startX, startY));
            return singlePointPath;
        }

        boolean[][] blocked = new boolean[WIDTH][HEIGHT];
        if (existingUnitList != null) {
            for (Unit unit : existingUnitList) {
                if (unit == null || unit == attackUnit || unit == targetUnit || !unit.isAlive()) {
                    continue;
                }
                int x = unit.getxCoordinate();
                int y = unit.getyCoordinate();
                if (isInBounds(x, y)) {
                    blocked[x][y] = true;
                }
            }
        }

        // Клетки атакующего и цели всегда проходимы, даже если в списке есть
        // совпадающий по координатам юнит.
        blocked[startX][startY] = false;
        blocked[goalX][goalY] = false;

        int[][] gScore = new int[WIDTH][HEIGHT];
        int[][] parentX = new int[WIDTH][HEIGHT];
        int[][] parentY = new int[WIDTH][HEIGHT];
        boolean[][] closed = new boolean[WIDTH][HEIGHT];

        for (int x = 0; x < WIDTH; x++) {
            Arrays.fill(gScore[x], INFINITY);
            Arrays.fill(parentX[x], -1);
            Arrays.fill(parentY[x], -1);
        }

        PriorityQueue<Node> open = new PriorityQueue<>();
        gScore[startX][startY] = 0;
        open.add(new Node(startX, startY, 0, heuristic(startX, startY, goalX, goalY)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            int x = current.x;
            int y = current.y;

            if (closed[x][y] || current.g > gScore[x][y]) {
                continue;
            }
            closed[x][y] = true;

            if (x == goalX && y == goalY) {
                return reconstructPath(parentX, parentY, startX, startY, goalX, goalY);
            }

            int nextG = gScore[x][y] + 1;
            for (int[] direction : DIRECTIONS) {
                int nextX = x + direction[0];
                int nextY = y + direction[1];

                if (!isInBounds(nextX, nextY)
                        || blocked[nextX][nextY]
                        || closed[nextX][nextY]) {
                    continue;
                }

                if (nextG < gScore[nextX][nextY]) {
                    gScore[nextX][nextY] = nextG;
                    parentX[nextX][nextY] = x;
                    parentY[nextX][nextY] = y;
                    int h = heuristic(nextX, nextY, goalX, goalY);
                    open.add(new Node(nextX, nextY, nextG, h));
                }
            }
        }

        return new ArrayList<>();
    }

    private static List<Edge> reconstructPath(int[][] parentX, int[][] parentY,
                                              int startX, int startY, int goalX, int goalY) {
        List<Edge> path = new ArrayList<>();
        int x = goalX;
        int y = goalY;
        while (true) {
            path.add(new Edge(x, y));
            if (x == startX && y == startY) {
                break;
            }
            int previousX = parentX[x][y];
            int previousY = parentY[x][y];
            if (previousX < 0 || previousY < 0) {
                return new ArrayList<>();
            }
            x = previousX;
            y = previousY;
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Эвристика для ходов по 8 направлениям с единичной стоимостью шага:
     * расстояние Чебышёва. Допустима и согласована, поэтому A* находит
     * кратчайший путь.
     */
    private static int heuristic(int x, int y, int goalX, int goalY) {
        return Math.max(Math.abs(x - goalX), Math.abs(y - goalY));
    }

    private static boolean isInBounds(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }

    private record Node(int x, int y, int g, int h) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            int byEstimatedTotal = Integer.compare(g + h, other.g + other.h);
            if (byEstimatedTotal != 0) {
                return byEstimatedTotal;
            }
            // При равной оценке сначала продвигаемся ближе к цели.
            int byHeuristic = Integer.compare(h, other.h);
            if (byHeuristic != 0) {
                return byHeuristic;
            }
            int byX = Integer.compare(x, other.x);
            return byX != 0 ? byX : Integer.compare(y, other.y);
        }
    }
}
