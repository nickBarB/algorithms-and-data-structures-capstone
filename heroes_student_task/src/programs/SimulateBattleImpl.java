package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SimulateBattleImpl implements SimulateBattle {
    // Программы выбирают цель случайно, поэтому один безрезультатный раунд допустим.
    private static final int MAX_IDLE_ROUNDS = 3;

    // Игра устанавливает поле по имени через reflection.
    private PrintBattleLog printBattleLog;

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        if (playerArmy == null || computerArmy == null) {
            return;
        }

        TurnOrder player = new TurnOrder(playerArmy.getUnits());
        TurnOrder computer = new TurnOrder(computerArmy.getUnits());
        long health = player.remainingHealth() + computer.remainingHealth();
        int idleRounds = 0;

        while (idleRounds < MAX_IDLE_ROUNDS && player.hasSurvivors() && computer.hasSurvivors()) {
            player.startRound();
            computer.startRound();

            TurnOrder active = player;
            TurnOrder opponent = computer;
            while (player.hasTurn() || computer.hasTurn()) {
                if (active.hasTurn()) {
                    performAttack(active.nextUnit());
                    if (!opponent.hasSurvivors() || !active.hasSurvivors()) {
                        return;
                    }
                }
                TurnOrder previous = active;
                active = opponent;
                opponent = previous;
            }

            long afterRound = player.remainingHealth() + computer.remainingHealth();
            idleRounds = afterRound < health ? 0 : idleRounds + 1;
            health = afterRound;
        }
    }

    private void performAttack(Unit attackingUnit) throws InterruptedException {
        Unit target = attackingUnit.getProgram().attack();
        if (printBattleLog != null) {
            printBattleLog.printBattleLog(attackingUnit, target);
        }
    }

    private static final class TurnOrder {
        private final List<Unit> units = new ArrayList<>();
        private int firstAlive;
        private int next;

        TurnOrder(List<Unit> army) {
            if (army != null) {
                for (Unit unit : army) {
                    if (unit != null && unit.isAlive()) {
                        units.add(unit);
                    }
                }
            }
            // Базовая атака в игре постоянна, поэтому порядок сохраняется между раундами.
            units.sort(Comparator.comparingInt(Unit::getBaseAttack).reversed());
        }

        boolean hasSurvivors() {
            // Погибшие не воскресают. За весь бой этот индекс проходит список один раз.
            firstAlive = skipDead(firstAlive);
            return firstAlive < units.size();
        }

        long remainingHealth() {
            long total = 0;
            for (Unit unit : units) {
                if (unit.isAlive()) {
                    total += unit.getHealth();
                }
            }
            return total;
        }

        void startRound() {
            next = firstAlive;
        }

        boolean hasTurn() {
            next = skipDead(next);
            return next < units.size();
        }

        Unit nextUnit() {
            return units.get(next++);
        }

        private int skipDead(int index) {
            while (index < units.size() && !units.get(index).isAlive()) {
                index++;
            }
            return index;
        }
    }
}
