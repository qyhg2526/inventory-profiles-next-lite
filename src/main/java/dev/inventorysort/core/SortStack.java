package dev.inventorysort.core;

/**
 * A count of items in a slot. {@code key} is any value whose equals/hashCode
 * describes two stacks being mergeable (item plus components in Minecraft).
 * An empty slot is represented by a null key and a zero count.
 */
public record SortStack<T>(T key, int count, int maxCount) {
    public SortStack {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
        if (count == 0) {
            if (key != null || maxCount != 0) {
                throw new IllegalArgumentException("empty stacks must have no key and no maximum");
            }
        } else {
            if (key == null) {
                throw new IllegalArgumentException("non-empty stacks need a key");
            }
            if (maxCount <= 0 || count > maxCount) {
                throw new IllegalArgumentException("count must be in [1, maxCount]");
            }
        }
    }

    public static <T> SortStack<T> empty() {
        return new SortStack<>(null, 0, 0);
    }

    public static <T> SortStack<T> of(T key, int count, int maxCount) {
        if (count == 0) {
            return empty();
        }
        return new SortStack<>(key, count, maxCount);
    }

    public boolean isEmpty() {
        return count == 0;
    }

    public boolean sameKey(SortStack<T> other) {
        return !isEmpty() && !other.isEmpty() && key.equals(other.key);
    }

    public SortStack<T> withCount(int newCount) {
        if (newCount == 0) {
            return empty();
        }
        return new SortStack<>(key, newCount, maxCount);
    }
}
