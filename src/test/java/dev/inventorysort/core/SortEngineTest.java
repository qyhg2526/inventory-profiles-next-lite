package dev.inventorysort.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.text.Collator;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SortEngineTest {
    private static final Comparator<String> NATURAL = Comparator.naturalOrder();

    private static SortStack<String> stack(String key, int count) {
        return SortStack.of(key, count, 64);
    }

    private static SortStack<String> full(String key) {
        return stack(key, 64);
    }

    private static SortStack<String> empty() {
        return SortStack.empty();
    }

    private static List<SortStack<String>> slots(SortStack<String>... entries) {
        return List.of(entries);
    }

    private static List<String> keys(List<SortStack<String>> stacks) {
        List<String> keys = new ArrayList<>();
        for (SortStack<String> stack : stacks) {
            keys.add(stack.isEmpty() ? "." : stack.key());
        }
        return keys;
    }

    /** Independent minimal simulator for the vanilla left-click (PICKUP) rule. */
    private static <T> List<SortStack<T>> simulate(List<SortStack<T>> initial, List<SortClick> clicks) {
        List<SortStack<T>> slots = new ArrayList<>(initial);
        SortStack<T> cursor = SortStack.empty();
        for (SortClick click : clicks) {
            assertEquals(0, click.button(), "planner must only use left clicks");
            SortStack<T> target = slots.get(click.slot());
            if (cursor.isEmpty() || target.isEmpty() || !cursor.sameKey(target)) {
                slots.set(click.slot(), cursor);
                cursor = target;
            } else {
                int moved = Math.min(target.maxCount() - target.count(), cursor.count());
                slots.set(click.slot(), target.withCount(target.count() + moved));
                cursor = cursor.withCount(cursor.count() - moved);
            }
        }
        assertTrue(cursor.isEmpty(), "plan must not leave items on the cursor");
        return slots;
    }

    private static <T> Map<T, Integer> totals(List<SortStack<T>> stacks) {
        Map<T, Integer> totals = new HashMap<>();
        for (SortStack<T> stack : stacks) {
            if (!stack.isEmpty()) {
                totals.merge(stack.key(), stack.count(), Integer::sum);
            }
        }
        return totals;
    }

    @Test
    void plainSortPacksEqualItemsAndLeavesHotbarStyleSlotsAlone() {
        // 3x3 grid: B5, A64, A10 / C64, A30, B60 / empty, C1, empty
        List<SortStack<String>> source = slots(
                stack("B", 5), full("A"), stack("A", 10),
                full("C"), stack("A", 30), stack("B", 60),
                empty(), stack("C", 1), empty());

        List<SortStack<String>> goal = SortEngine.buildGoal(source, 3, 3, NATURAL, SortStyle.REGULAR);

        // A=104 -> 64,40; B=65 -> 64,1; C=65 -> 64,1.
        assertEquals(slots(full("A"), stack("A", 40), full("B"),
                stack("B", 1), full("C"), stack("C", 1),
                empty(), empty(), empty()), goal);
        SortPlan<String> plan = SortEngine.plan(source, goal);
        assertEquals(goal, simulate(source, plan.clicks()));
        assertEquals(totals(source), totals(plan.target()));
    }

    @Test
    void rowsPlacesSingleStacksOfDifferentTypesOnDifferentRows() {
        List<SortStack<String>> source = slots(
                stack("C", 1), empty(), empty(),
                stack("B", 1), empty(), empty(),
                stack("A", 1), empty(), empty());
        List<SortStack<String>> goal = SortEngine.buildGoal(source, 3, 3, NATURAL, SortStyle.ROWS);

        assertEquals(List.of("A", ".", ".", "B", ".", ".", "C", ".", "."), keys(goal));
        assertEquals(goal, simulate(source, SortEngine.plan(source, goal).clicks()));
    }

    @Test
    void columnsPlacesSingleStacksOfDifferentTypesOnDifferentColumns() {
        List<SortStack<String>> source = slots(
                stack("C", 1), empty(), empty(),
                stack("B", 1), empty(), empty(),
                stack("A", 1), empty(), empty());
        List<SortStack<String>> goal = SortEngine.buildGoal(source, 3, 3, NATURAL, SortStyle.COLUMNS);

        assertEquals(List.of("A", "B", "C", ".", ".", ".", ".", ".", "."), keys(goal));
        assertEquals(goal, simulate(source, SortEngine.plan(source, goal).clicks()));
    }

    @Test
    void rowsUsesBandsWhenThereAreMoreGroupsThanRows() {
        // 9x3 grid, four groups of four stacks each.
        List<SortStack<String>> source = new ArrayList<>();
        for (String key : List.of("A", "B", "C", "D")) {
            for (int i = 0; i < 4; i++) {
                source.add(full(key));
            }
        }
        while (source.size() < 27) {
            source.add(empty());
        }
        List<SortStack<String>> goal = SortEngine.buildGoal(source, 9, 3, NATURAL, SortStyle.ROWS);

        // Bands of width 4 and 5: A/B/C in the first three rows of the first
        // band, D in the first row of the second band.
        List<String> expectedKeys = new ArrayList<>(Collections.nCopies(27, "."));
        for (int i = 0; i < 4; i++) {
            expectedKeys.set(i, "A");
            expectedKeys.set(9 + i, "B");
            expectedKeys.set(18 + i, "C");
            expectedKeys.set(4 + i, "D");
        }
        assertEquals(expectedKeys, keys(goal));
        assertEquals(goal, simulate(source, SortEngine.plan(source, goal).clicks()));
    }

    @Test
    void partialStacksCanBeExchangedWithFullStacks() {
        // Both layouts are already normalised, so phase two only has to move
        // the single partial stack from the second slot to the first.
        SortStack<String> partial = stack("A", 10);
        SortStack<String> full = full("A");
        List<SortStack<String>> source = slots(partial, full, full("B"), empty());
        List<SortStack<String>> goal = slots(full, partial, full("B"), empty());

        SortPlan<String> plan = SortEngine.plan(source, goal);
        assertEquals(goal, simulate(source, plan.clicks()));
        assertTrue(plan.clicks().size() <= 3);
    }

    @Test
    void alreadySortedInventoryNeedsNoClicks() {
        List<SortStack<String>> source = slots(full("A"), partial("A"), full("B"), empty());
        SortPlan<String> plan = SortEngine.plan(source, source);
        assertEquals(List.of(), plan.clicks());
    }

    @Test
    void fullInventoryCanBeSortedWithoutAnyFreeSlot() {
        List<SortStack<String>> source = slots(
                stack("B", 12), stack("C", 30), stack("A", 55), stack("B", 64));
        List<SortStack<String>> goal = SortEngine.buildGoal(source, 2, 2, NATURAL, SortStyle.REGULAR);
        assertEquals(keys(slots(full("A"), stack("B", 64), stack("B", 12), stack("C", 30))), keys(goal));
        assertEquals(goal, simulate(source, SortEngine.plan(source, goal).clicks()));
    }

    @Test
    void invalidInputsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SortStack<>("A", 65, 64));
        assertThrows(IllegalArgumentException.class, () -> new SortStack<>("A", 0, 64));
        assertThrows(IllegalArgumentException.class, () -> new SortClick(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SortClick(0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> SortEngine.buildGoal(slots(full("A")), 2, 2, NATURAL, SortStyle.REGULAR));
    }

    @Test
    void sortModeCycleWrapsInBothDirections() {
        assertEquals(SortMode.ITEM_NAME, SortMode.DEFAULT.next(1));
        assertEquals(SortMode.ACCUMULATED_COUNT_ASCENDING, SortMode.DEFAULT.next(-1));
        assertEquals(SortMode.DEFAULT, SortMode.byId("not-a-mode"));
        assertEquals(SortMode.RAW_ID, SortMode.byId("raw_id"));
    }

    @Test
    void nameComparatorUsesNaturalNumberOrdering() {
        Collator collator = Collator.getInstance(Locale.US);
        assertTrue(NaturalStringComparator.compare("Item 2", "Item 10", collator) < 0);
        assertTrue(NaturalStringComparator.compare("item 02", "item 2", collator) < 0);
        assertTrue(NaturalStringComparator.compare("Item 20", "Item 3", collator) > 0);
        assertEquals(0, NaturalStringComparator.compare("same", "same", collator));
    }

    @Test
    void randomizedLayoutsAndPlansPreserveEveryItem() {
        Random random = new Random(0x5EED5EEDL);
        int[][] dimensions = {
                {1, 1}, {2, 2}, {3, 3}, {5, 1}, {1, 5}, {9, 3}, {9, 6},
                {6, 9}, {4, 7}, {8, 5}, {2, 13}, {12, 12}
        };
        int[] maximums = {1, 16, 64};
        int[] sortStyles = {0, 1, 2};

        for (int iteration = 0; iteration < 5000; iteration++) {
            int[] dimension = dimensions[random.nextInt(dimensions.length)];
            int width = dimension[0];
            int height = dimension[1];
            int size = width * height;

            int keyCount = 1 + random.nextInt(Math.min(size, 10));
            List<String> keyOrder = new ArrayList<>();
            Map<String, Integer> maximumByKey = new HashMap<>();
            for (int k = 0; k < keyCount; k++) {
                String key = "item-" + k;
                keyOrder.add(key);
                maximumByKey.put(key, maximums[random.nextInt(maximums.length)]);
            }
            // Different orderings for the comparator make sure packing and
            // placement do not rely on keys already being in alphabetical order.
            List<String> comparatorOrder = new ArrayList<>(keyOrder);
            Collections.shuffle(comparatorOrder, random);
            Map<String, Integer> rank = new HashMap<>();
            for (int i = 0; i < comparatorOrder.size(); i++) {
                rank.put(comparatorOrder.get(i), i);
            }
            Comparator<String> order = Comparator.comparingInt(rank::get);

            List<SortStack<String>> source = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                String key = keyOrder.get(random.nextInt(keyCount));
                int maxCount = maximumByKey.get(key);
                int count = random.nextInt(maxCount + 1);
                source.add(SortStack.of(key, count, maxCount));
            }
            // Occasionally force a nearly/fully packed inventory, which is
            // where cursor-only swaps are easiest to get wrong.
            if (iteration % 7 == 0) {
                for (int i = 0; i < size; i++) {
                    SortStack<String> stack = source.get(i);
                    if (!stack.isEmpty()) {
                        source.set(i, stack.withCount(stack.maxCount()));
                    }
                }
            }

            SortStyle style = switch (sortStyles[random.nextInt(sortStyles.length)]) {
                case 0 -> SortStyle.REGULAR;
                case 1 -> SortStyle.COLUMNS;
                default -> SortStyle.ROWS;
            };

            List<SortStack<String>> goal = SortEngine.buildGoal(source, width, height, order, style);
            SortPlan<String> plan = SortEngine.plan(source, goal);
            List<SortStack<String>> actual = simulate(source, plan.clicks());

            assertEquals(goal, actual, "iteration " + iteration + " " + width + "x" + height + " " + style);
            assertEquals(totals(source), totals(plan.target()),
                    "goal must preserve the item multiset at iteration " + iteration);
            assertEquals(totals(source), totals(actual),
                    "clicks must preserve the item multiset at iteration " + iteration);
            assertEquals(source.size(), actual.size());
            assertTrue(plan.clicks().size() <= 5000, "unexpectedly long plan");
        }
    }

    private static SortStack<String> partial(String key) {
        return stack(key, 11);
    }
}
