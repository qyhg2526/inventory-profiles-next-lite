package dev.inventorysort.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java sorting logic:
 * <ol>
 *   <li>pack equal stacks into full stacks followed by one remainder,</li>
 *   <li>place the item groups in the chosen order/row/column layout,</li>
 *   <li>turn that desired layout into a sequence of vanilla left clicks.</li>
 * </ol>
 *
 * <p>Nothing in this class knows about Minecraft. The client side supplies
 * stack keys, maximum stack sizes and an ordering comparator.</p>
 */
public final class SortEngine {
    private static final int MAX_PLANNED_CLICKS = 20_000;

    private SortEngine() {
    }

    /**
     * Builds the desired slot contents.
     *
     * @param source grid slots in display order (row-major)
     * @param width  grid width; must satisfy width * height == source.size()
     * @param height grid height
     * @param order  full ordering of mergeable stack keys
     * @param style  regular, grouped in columns or grouped in rows
     */
    public static <T> List<SortStack<T>> buildGoal(List<SortStack<T>> source,
                                                   int width,
                                                   int height,
                                                   Comparator<? super T> order,
                                                   SortStyle style) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(style, "style");
        if (width <= 0 || height <= 0 || width * height != source.size()) {
            throw new IllegalArgumentException("grid dimensions do not match the source size");
        }

        Map<T, int[]> totals = new LinkedHashMap<>();
        for (SortStack<T> stack : source) {
            if (stack.isEmpty()) {
                continue;
            }
            int[] aggregate = totals.computeIfAbsent(stack.key(), ignored -> new int[]{0, 0});
            aggregate[0] += stack.count();
            if (aggregate[1] == 0) {
                aggregate[1] = stack.maxCount();
            } else if (aggregate[1] != stack.maxCount()) {
                throw new IllegalArgumentException("one stack key has inconsistent maximum stack sizes");
            }
        }

        List<Map.Entry<T, int[]>> sortedGroups = new ArrayList<>(totals.entrySet());
        sortedGroups.sort((left, right) -> order.compare(left.getKey(), right.getKey()));

        List<List<SortStack<T>>> packedGroups = new ArrayList<>(sortedGroups.size());
        List<SortStack<T>> flat = new ArrayList<>();
        for (Map.Entry<T, int[]> entry : sortedGroups) {
            T key = entry.getKey();
            int total = entry.getValue()[0];
            int maxCount = entry.getValue()[1];
            List<SortStack<T>> stacks = new ArrayList<>();
            int remaining = total;
            while (remaining > 0) {
                int count = Math.min(maxCount, remaining);
                SortStack<T> stack = SortStack.of(key, count, maxCount);
                stacks.add(stack);
                flat.add(stack);
                remaining -= count;
            }
            packedGroups.add(stacks);
        }

        if (style != SortStyle.REGULAR && width > 1 && height > 1) {
            List<SortStack<T>> arranged = GridGrouper.arrange(packedGroups, width, height, style == SortStyle.ROWS);
            if (arranged != null) {
                return List.copyOf(arranged);
            }
        }

        List<SortStack<T>> result = new ArrayList<>(source.size());
        result.addAll(flat);
        while (result.size() < source.size()) {
            result.add(SortStack.empty());
        }
        return List.copyOf(result);
    }

    /**
     * Plans clicks that turn {@code current} into {@code goal} using only the
     * cursor and the listed slots. The cursor is assumed to be empty.
     *
     * <p>The plan preserves every item: it only swaps whole stacks, merges
     * equal stacks and splits stacks by picking one up and placing its
     * remainder back into the slot it came from. No slot outside the supplied
     * lists is ever clicked.</p>
     */
    public static <T> SortPlan<T> plan(List<SortStack<T>> current, List<SortStack<T>> goal) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(goal, "goal");
        if (current.size() != goal.size()) {
            throw new IllegalArgumentException("current and goal must have the same slot count");
        }
        for (SortStack<T> stack : current) {
            Objects.requireNonNull(stack, "current stack");
        }
        for (SortStack<T> stack : goal) {
            Objects.requireNonNull(stack, "goal stack");
        }

        Simulation<T> simulation = new Simulation<>(current);

        // Phase 1: collect each type's items into full stacks plus at most
        // one partial stack. This stays inside the slots currently holding
        // that type, so it does not depend on the target ordering yet.
        LinkedHashMap<T, List<Integer>> slotsByKey = new LinkedHashMap<>();
        for (int i = 0; i < simulation.slots.size(); i++) {
            SortStack<T> stack = simulation.slots.get(i);
            if (!stack.isEmpty()) {
                slotsByKey.computeIfAbsent(stack.key(), ignored -> new ArrayList<>()).add(i);
            }
        }
        for (Map.Entry<T, List<Integer>> entry : slotsByKey.entrySet()) {
            T key = entry.getKey();
            while (countNonFull(simulation.slots, key, entry.getValue()) > 1) {
                int first = -1;
                int second = -1;
                for (int index : entry.getValue()) {
                    SortStack<T> stack = simulation.slots.get(index);
                    if (!stack.isEmpty() && stack.key().equals(key) && stack.count() < stack.maxCount()) {
                        if (first < 0) {
                            first = index;
                        } else {
                            second = index;
                            break;
                        }
                    }
                }
                if (second < 0) {
                    throw new IllegalStateException("could not find two partial stacks to consolidate");
                }
                simulation.click(first);
                simulation.click(second);
                if (!simulation.cursor.isEmpty()) {
                    simulation.click(first);
                }
                if (!simulation.cursor.isEmpty()) {
                    throw new IllegalStateException("cursor must be empty after consolidating stacks");
                }
            }
        }

        // Phase 2: move whole stacks until every slot has the right key (or
        // is empty). Each different-key swap costs three left clicks.
        for (int i = 0; i < simulation.slots.size(); i++) {
            SortStack<T> now = simulation.slots.get(i);
            SortStack<T> wanted = goal.get(i);
            if (now.isEmpty() && wanted.isEmpty()) {
                continue;
            }
            if (!now.isEmpty() && !wanted.isEmpty() && now.sameKey(wanted)) {
                continue;
            }

            if (wanted.isEmpty()) {
                int emptySlot = findLater(simulation.slots, i, SortStack::isEmpty);
                if (emptySlot < 0) {
                    throw new IllegalStateException("no empty slot available for stack relocation");
                }
                simulation.click(i);      // pick up now
                simulation.click(emptySlot); // put it into the empty slot
            } else if (now.isEmpty()) {
                int source = findLater(simulation.slots, i, candidate -> candidate.sameKey(wanted));
                if (source < 0) {
                    throw new IllegalStateException("missing source stack for " + wanted.key());
                }
                simulation.click(source); // pick up wanted
                simulation.click(i);      // put it into the empty slot
            } else {
                int source = findLater(simulation.slots, i, candidate -> candidate.sameKey(wanted));
                if (source < 0) {
                    throw new IllegalStateException("missing swap source for " + wanted.key());
                }
                // pick now up, swap it through source, put the wanted stack
                // into i, and leave the cursor empty again.
                simulation.click(i);
                simulation.click(source);
                simulation.click(i);
            }
            if (!simulation.cursor.isEmpty()) {
                throw new IllegalStateException("cursor must be empty after relocating stacks");
            }
        }

        // Phase 3: whole stacks now have the right keys, but the single
        // partial stack of a type may be in a slot where the layout wants a
        // full stack (or vice versa). Three clicks exchange those two stacks.
        for (int i = 0; i < simulation.slots.size(); i++) {
            SortStack<T> now = simulation.slots.get(i);
            SortStack<T> wanted = goal.get(i);
            if (now.count() == wanted.count()) {
                continue;
            }
            if (now.isEmpty() || wanted.isEmpty() || !now.sameKey(wanted)) {
                throw new IllegalStateException("slot keys differ after relocation at " + i);
            }
            int maxCount = now.maxCount();
            if (now.count() == maxCount && wanted.count() < maxCount) {
                int partialSource = findLater(simulation.slots, i,
                        candidate -> candidate.sameKey(wanted) && candidate.count() == wanted.count());
                if (partialSource < 0 || goal.get(partialSource).count() != maxCount) {
                    throw new IllegalStateException("missing partial/full exchange partner");
                }
                // now (full) -> cursor; click the partial slot so it becomes
                // full and the remainder lands on the cursor; put the remainder
                // back into now.
                simulation.click(i);
                simulation.click(partialSource);
                simulation.click(i);
            } else if (now.count() < maxCount && wanted.count() == maxCount) {
                // Several full stacks of this key may follow i. Pick the one
                // that wants the partial stack currently sitting in i; it is
                // not necessarily the first full stack we encounter.
                int fullSource = -1;
                for (int j = i + 1; j < simulation.slots.size(); j++) {
                    SortStack<T> candidate = simulation.slots.get(j);
                    if (candidate.sameKey(wanted)
                            && candidate.count() == maxCount
                            && goal.get(j).count() == now.count()) {
                        fullSource = j;
                        break;
                    }
                }
                if (fullSource < 0) {
                    throw new IllegalStateException("missing full/partial exchange partner");
                }
                simulation.click(fullSource);
                simulation.click(i);
                simulation.click(fullSource);
            } else {
                throw new IllegalStateException("unsupported count redistribution at slot " + i);
            }
            if (!simulation.cursor.isEmpty()) {
                throw new IllegalStateException("cursor must be empty after exchanging partial stacks");
            }
        }

        simulation.verify(goal);
        return new SortPlan<>(goal, simulation.clicks);
    }

    private static <T> int countNonFull(List<SortStack<T>> slots, T key, List<Integer> indices) {
        int count = 0;
        for (int index : indices) {
            SortStack<T> stack = slots.get(index);
            if (!stack.isEmpty() && stack.key().equals(key) && stack.count() < stack.maxCount()) {
                count++;
            }
        }
        return count;
    }

    private static <T> int findLater(List<SortStack<T>> slots, int fromExclusive, java.util.function.Predicate<SortStack<T>> predicate) {
        for (int index = fromExclusive + 1; index < slots.size(); index++) {
            if (predicate.test(slots.get(index))) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Predicts the vanilla left-click (PICKUP, button 0) result on one slot.
     */
    private static final class Simulation<T> {
        final List<SortStack<T>> slots;
        final List<SortClick> clicks = new ArrayList<>();
        SortStack<T> cursor = SortStack.empty();

        Simulation(List<SortStack<T>> initial) {
            this.slots = new ArrayList<>(initial);
        }

        void click(int index) {
            if (index < 0 || index >= slots.size()) {
                throw new IllegalStateException("click outside the planning area: " + index);
            }
            if (clicks.size() >= MAX_PLANNED_CLICKS) {
                throw new IllegalStateException("sort plan exceeded the click safety limit");
            }
            SortStack<T> target = slots.get(index);
            if (cursor.isEmpty() || target.isEmpty() || !cursor.sameKey(target)) {
                slots.set(index, cursor);
                cursor = target;
            } else {
                int room = target.maxCount() - target.count();
                int moved = Math.min(room, cursor.count());
                slots.set(index, target.withCount(target.count() + moved));
                cursor = cursor.withCount(cursor.count() - moved);
            }
            clicks.add(new SortClick(index, 0));
        }

        void verify(List<SortStack<T>> goal) {
            if (!cursor.isEmpty()) {
                throw new IllegalStateException("plan ended with a non-empty cursor");
            }
            if (slots.size() != goal.size()) {
                throw new IllegalStateException("plan verification slot count mismatch");
            }
            for (int i = 0; i < slots.size(); i++) {
                SortStack<T> actual = slots.get(i);
                SortStack<T> expected = goal.get(i);
                if (actual.isEmpty() != expected.isEmpty()) {
                    throw new IllegalStateException("plan verification emptiness mismatch at " + i);
                }
                if (!actual.isEmpty()
                        && (!actual.key().equals(expected.key()) || actual.count() != expected.count())) {
                    throw new IllegalStateException("plan verification mismatch at " + i
                            + ": got " + actual.count() + " of " + actual.key()
                            + ", wanted " + expected.count() + " of " + expected.key());
                }
            }
        }
    }
}
