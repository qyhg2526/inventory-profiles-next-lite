package dev.inventorysort.core;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

/**
 * Natural ("file explorer") string ordering: digit runs compare numerically,
 * hyphens are ignored for the primary comparison and used as a tie-breaker,
 * and other characters are compared through the supplied collator.
 */
public final class NaturalStringComparator {
    private NaturalStringComparator() {
    }

    public static int compare(String left, String right, Collator characterCollator) {
        int leftIndex = 0;
        int rightIndex = 0;
        List<Integer> leftMinusCounts = new ArrayList<>();
        List<Integer> rightMinusCounts = new ArrayList<>();

        while (true) {
            int leftStart = leftIndex;
            int rightStart = rightIndex;
            while (leftIndex < left.length() && left.charAt(leftIndex) == '-') {
                leftIndex++;
            }
            while (rightIndex < right.length() && right.charAt(rightIndex) == '-') {
                rightIndex++;
            }
            if (leftIndex != leftStart || rightIndex != rightStart) {
                leftMinusCounts.add(leftIndex - leftStart);
                rightMinusCounts.add(rightIndex - rightStart);
            }

            if (leftIndex >= left.length() || rightIndex >= right.length()) {
                if (leftIndex < left.length()) {
                    return 1;
                }
                if (rightIndex < right.length()) {
                    return -1;
                }
                int minusComparison = compareCounts(leftMinusCounts, rightMinusCounts);
                return minusComparison != 0 ? minusComparison : left.compareTo(right);
            }

            char leftChar = left.charAt(leftIndex);
            char rightChar = right.charAt(rightIndex);
            boolean leftDigit = isAsciiDigit(leftChar);
            boolean rightDigit = isAsciiDigit(rightChar);
            if (leftDigit && rightDigit) {
                int leftDigitsStart = leftIndex;
                int rightDigitsStart = rightIndex;
                while (leftIndex < left.length() && isAsciiDigit(left.charAt(leftIndex))) {
                    leftIndex++;
                }
                while (rightIndex < right.length() && isAsciiDigit(right.charAt(rightIndex))) {
                    rightIndex++;
                }
                int numberComparison = compareUnsignedNumberRuns(
                        left.substring(leftDigitsStart, leftIndex),
                        right.substring(rightDigitsStart, rightIndex));
                if (numberComparison != 0) {
                    return numberComparison;
                }
            } else {
                int characterComparison = characterCollator.compare(
                        String.valueOf(leftChar), String.valueOf(rightChar));
                if (characterComparison != 0) {
                    return characterComparison;
                }
                leftIndex++;
                rightIndex++;
            }
        }
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }

    private static int compareUnsignedNumberRuns(String left, String right) {
        int leftStart = 0;
        while (leftStart < left.length() - 1 && left.charAt(leftStart) == '0') {
            leftStart++;
        }
        int rightStart = 0;
        while (rightStart < right.length() - 1 && right.charAt(rightStart) == '0') {
            rightStart++;
        }
        String leftSignificant = left.substring(leftStart);
        String rightSignificant = right.substring(rightStart);
        int byLength = Integer.compare(leftSignificant.length(), rightSignificant.length());
        if (byLength != 0) {
            return byLength;
        }
        return leftSignificant.compareTo(rightSignificant);
    }

    private static int compareCounts(List<Integer> left, List<Integer> right) {
        int shared = Math.min(left.size(), right.size());
        for (int i = 0; i < shared; i++) {
            int comparison = Integer.compare(left.get(i), right.get(i));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }
}
