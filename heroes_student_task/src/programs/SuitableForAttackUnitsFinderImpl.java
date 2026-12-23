package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        List<Unit> targets = new ArrayList<>();
        if (unitsByRow == null || unitsByRow.isEmpty()) {
            return targets;
        }

        // Обходим столбцы от переднего края армии к тылу. Ноль означает свободную линию.
        int[] lastOccupiedDepth = new int[Battlefield.HEIGHT];
        int columns = unitsByRow.size();
        for (int depth = 1; depth <= columns; depth++) {
            int column = isLeftArmyTarget ? columns - depth : depth - 1;
            List<Unit> units = unitsByRow.get(column);
            if (units == null) {
                continue;
            }
            for (Unit unit : units) {
                if (unit == null || !unit.isAlive()) {
                    continue;
                }
                int y = unit.getyCoordinate();
                if (y < 0 || y >= Battlefield.HEIGHT) {
                    continue;
                }
                // Блокирует только соседняя клетка. Пустой столбец разрывает прикрытие.
                if (depth == 1 || lastOccupiedDepth[y] != depth - 1) {
                    targets.add(unit);
                }
                lastOccupiedDepth[y] = depth;
            }
        }
        return targets;
    }
}
