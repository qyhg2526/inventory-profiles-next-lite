package dev.inventorysort.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lays already sorted groups of stacks out on a grid.
 *
 * <p>ROWS prefers to keep each item group inside one horizontal run while
 * packing groups into vertical bands. COLUMNS is the transpose of the same
 * process and therefore prefers whole columns. This mirrors the observable
 * result of Inventory Profiles Next's "sort in rows" and "sort in columns"
 * post-actions and is a Java reimplementation of their band-grouping logic.
 * Inventory Profiles Next is Copyright (c) jsnimda, Plamen K. Kosseff and
 * contributors and is licensed under AGPL-3.0-or-later.</p>
 */
final class GridGrouper {
    private GridGrouper() {
    }

    /**
     * @param groups    ordered item groups, each containing the packed stacks
     *                  of one mergeable item type
     * @param inRows    true for ROWS, false for COLUMNS
     * @return the laid-out grid, or null if no fitting band layout exists
     */
    static <T> List<SortStack<T>> arrange(List<List<SortStack<T>>> groups,
                                          int width,
                                          int height,
                                          boolean inRows) {
        if (groups.isEmpty() || width <= 0 || height <= 0) {
            return null;
        }
        int[] counts = new int[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            counts[i] = groups.get(i).size();
        }

        int[][] placed;
        if (inRows) {
            placed = rowBandSlots(counts, width, height);
        } else {
            int[][] transposed = rowBandSlots(counts, height, width);
            if (transposed == null) {
                return null;
            }
            placed = new int[transposed.length][];
            for (int g = 0; g < transposed.length; g++) {
                placed[g] = new int[transposed[g].length];
                for (int i = 0; i < transposed[g].length; i++) {
                    int index = transposed[g][i];
                    // (row, column) in the transposed H x W grid -> original W x H grid.
                    placed[g][i] = (index % height) * width + (index / height);
                }
            }
        }
        if (placed == null) {
            return null;
        }

        List<SortStack<T>> grid = new ArrayList<>(width * height);
        for (int i = 0; i < width * height; i++) {
            grid.add(SortStack.empty());
        }
        for (int g = 0; g < groups.size(); g++) {
            List<SortStack<T>> stacks = groups.get(g);
            int[] slots = placed[g];
            int put = Math.min(stacks.size(), slots.length);
            for (int i = 0; i < put; i++) {
                grid.set(slots[i], stacks.get(i));
            }
        }
        return grid;
    }

    /**
     * Runs the band candidate search on a grid and returns grid slot indices
     * for each group (row-major numbering).
     */
    private static int[][] rowBandSlots(int[] groupStackCounts, int width, int height) {
        if (groupStackCounts.length == 0) {
            return null;
        }
        Candidate best = null;
        for (int bandCount = 1; bandCount <= width; bandCount++) {
            // A band can hold at most height cells per allocated column, and
            // each non-empty group needs at least one cell.
            if (groupStackCounts.length > height * bandCount) {
                continue;
            }
            Candidate candidate = new Candidate(groupStackCounts, distribute(width, bandCount), height);
            if (!candidate.succeeded) {
                continue;
            }
            if (candidate.brokenGroups == 0) {
                return candidate.slotsByGroup();
            }
            if (best == null || candidate.brokenGroups < best.brokenGroups) {
                best = candidate;
            }
        }
        return best == null ? null : best.slotsByGroup();
    }

    /** Splits totalWidth into bandCount band widths; e.g. 9 over 2 -> [4, 5]. */
    private static int[] distribute(int totalWidth, int bandCount) {
        int[] widths = new int[bandCount];
        for (int i = 0; i < bandCount; i++) {
            widths[i] = totalWidth * (i + 1) / bandCount - totalWidth * i / bandCount;
        }
        return widths;
    }

    private static final class Candidate {
        final int[] groupCounts;
        final int[] bandWidths;
        final int height;
        final int width;
        final List<Cell> cells = new ArrayList<>();
        final List<List<Cell>> chosen = new ArrayList<>();
        int cursor;
        boolean allowBroken;
        int brokenGroups;
        boolean succeeded = true;

        Candidate(int[] groupCounts, int[] bandWidths, int height) {
            this.groupCounts = groupCounts;
            this.bandWidths = bandWidths;
            this.height = height;
            int sum = 0;
            for (int width : bandWidths) {
                sum += width;
            }
            this.width = sum;

            int x = 0;
            for (int band = 0; band < bandWidths.length; band++) {
                for (int row = 0; row < height; row++) {
                    cells.add(new Cell(bandWidths[band], row, band, row * width + x));
                }
                x += bandWidths[band];
            }

            for (int count : groupCounts) {
                List<Cell> room = findCellsForRoom(count);
                if (room.isEmpty()) {
                    succeeded = false;
                    return;
                }
                for (Cell cell : room) {
                    cell.occupied = true;
                }
                chosen.add(room);
                if (!isConnected(room)) {
                    brokenGroups++;
                }
            }
        }

        private boolean findEmptyCell() {
            while (true) {
                while (cursor < cells.size()) {
                    if (!cells.get(cursor).occupied) {
                        return true;
                    }
                    cursor++;
                }
                if (allowBroken) {
                    return false;
                }
                allowBroken = true;
                cursor = 0;
            }
        }

        private List<Cell> findCellsForRoom(int slotCount) {
            if (!findEmptyCell()) {
                return List.of();
            }

            if (!allowBroken) {
                int initialBand = cells.get(cursor).bandIndex;
                int totalRoom = 0;
                int neededCells = 0;
                for (int i = cursor; i < cells.size(); i++) {
                    totalRoom += cells.get(i).room;
                    neededCells++;
                    if (totalRoom >= slotCount) {
                        // Prefer a run that stays in the current band or is
                        // short enough not to wrap awkwardly.
                        if (neededCells > height || cells.get(i).bandIndex == initialBand) {
                            return new ArrayList<>(cells.subList(cursor, cursor + neededCells));
                        }
                        cursor = (initialBand + 1) * height;
                        break;
                    }
                }
            }

            // No unbroken run fits (or a previous group already forced us to
            // allow broken groups): take any free cells in display order.
            List<Cell> result = new ArrayList<>();
            int remaining = slotCount;
            while (remaining > 0) {
                if (!findEmptyCell()) {
                    return List.of();
                }
                Cell cell = cells.get(cursor);
                remaining -= cell.room;
                result.add(cell);
                cell.occupied = true;
            }
            return result;
        }

        int[][] slotsByGroup() {
            int[][] result = new int[chosen.size()][];
            for (int g = 0; g < chosen.size(); g++) {
                List<Integer> slots = new ArrayList<>();
                for (Cell cell : chosen.get(g)) {
                    for (int i = 0; i < cell.room; i++) {
                        slots.add(cell.slotStart + i);
                    }
                }
                result[g] = slots.stream().mapToInt(Integer::intValue).toArray();
            }
            return result;
        }
    }

    private static boolean isConnected(List<Cell> group) {
        if (group.isEmpty()) {
            return true;
        }
        Set<Long> remaining = new HashSet<>();
        for (Cell cell : group) {
            remaining.add(key(cell.rowIndex, cell.bandIndex));
        }
        ArrayList<Long> queue = new ArrayList<>();
        queue.add(key(group.get(0).rowIndex, group.get(0).bandIndex));
        while (!queue.isEmpty()) {
            long current = queue.remove(queue.size() - 1);
            if (!remaining.remove(current)) {
                continue;
            }
            int row = (int) (current >> 32);
            int band = (int) current;
            addIfPresent(queue, remaining, key(row - 1, band));
            addIfPresent(queue, remaining, key(row + 1, band));
            addIfPresent(queue, remaining, key(row, band - 1));
            addIfPresent(queue, remaining, key(row, band + 1));
        }
        return remaining.isEmpty();
    }

    private static void addIfPresent(List<Long> queue, Set<Long> remaining, long key) {
        if (remaining.contains(key)) {
            queue.add(key);
        }
    }

    private static long key(int row, int column) {
        return ((long) row << 32) | (column & 0xffffffffL);
    }

    private static final class Cell {
        final int room;
        final int rowIndex;
        final int bandIndex;
        final int slotStart;
        boolean occupied;

        Cell(int room, int rowIndex, int bandIndex, int slotStart) {
            this.room = room;
            this.rowIndex = rowIndex;
            this.bandIndex = bandIndex;
            this.slotStart = slotStart;
        }
    }
}
