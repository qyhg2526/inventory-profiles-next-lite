package dev.inventorysort.core;

import java.util.List;

public record SortPlan<T>(List<SortStack<T>> target, List<SortClick> clicks) {
    public SortPlan {
        target = List.copyOf(target);
        clicks = List.copyOf(clicks);
    }
}
