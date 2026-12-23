package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GeneratePresetImpl implements GeneratePreset {

    private static final int MAX_UNITS_PER_TYPE = 11;

    /**
     * Сортировка типов юнитов по убыванию эффективности:
     * сначала по отношению атаки к стоимости, затем по отношению здоровья к стоимости.
     * Отношения сравниваются умножением, чтобы избежать погрешностей double.
     */
    private static final Comparator<Unit> EFFICIENCY_COMPARATOR = (first, second) -> {
        long attackLeft = (long) second.getBaseAttack() * first.getCost();
        long attackRight = (long) first.getBaseAttack() * second.getCost();
        int byAttack = Long.compare(attackLeft, attackRight);
        if (byAttack != 0) {
            return byAttack;
        }

        long healthLeft = (long) second.getHealth() * first.getCost();
        long healthRight = (long) first.getHealth() * second.getCost();
        return Long.compare(healthLeft, healthRight);
    };

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        Army army = new Army();
        if (unitList == null || unitList.isEmpty() || maxPoints <= 0) {
            army.setPoints(0);
            return army;
        }

        List<Unit> sortedTypes = new ArrayList<>(unitList.size());
        for (Unit unit : unitList) {
            if (unit != null && unit.getCost() > 0 && unit.getCost() <= maxPoints) {
                sortedTypes.add(unit);
            }
        }
        sortedTypes.sort(EFFICIENCY_COMPARATOR);

        Map<String, Integer> countByType = new HashMap<>();
        int remainingPoints = maxPoints;

        for (Unit prototype : sortedTypes) {
            int freeCells = Battlefield.ARMY_CELLS - army.getUnits().size();
            if (remainingPoints == 0 || freeCells == 0) {
                break;
            }

            String type = prototype.getUnitType();
            int taken = countByType.getOrDefault(type, 0);
            int affordable = remainingPoints / prototype.getCost();
            int count = Math.min(Math.min(affordable, freeCells), MAX_UNITS_PER_TYPE - taken);
            if (count == 0) {
                continue;
            }

            for (int i = 1; i <= count; i++) {
                army.getUnits().add(createUnit(prototype, taken + i, army.getUnits().size()));
            }
            countByType.put(type, taken + count);
            remainingPoints -= count * prototype.getCost();
        }

        army.setPoints(maxPoints - remainingPoints);
        return army;
    }

    private static Unit createUnit(Unit prototype, int ordinal, int cell) {
        // Начинаем с передней линии левой армии и заполняем каждый столбец по y.
        int x = Battlefield.ARMY_COLUMNS - 1 - cell / Battlefield.HEIGHT;
        int y = cell % Battlefield.HEIGHT;
        return new Unit(
                prototype.getUnitType() + " " + ordinal,
                prototype.getUnitType(),
                prototype.getHealth(),
                prototype.getBaseAttack(),
                prototype.getCost(),
                prototype.getAttackType(),
                copyBonuses(prototype.getAttackBonuses()),
                copyBonuses(prototype.getDefenceBonuses()),
                x, y
        );
    }

    private static Map<String, Double> copyBonuses(Map<String, Double> bonuses) {
        return bonuses == null ? new HashMap<>() : new HashMap<>(bonuses);
    }
}
