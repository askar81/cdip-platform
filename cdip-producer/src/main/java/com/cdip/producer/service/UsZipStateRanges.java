package com.cdip.producer.service;

import java.util.List;
import java.util.Map;

/**
 * Approximate USPS 3-digit ZIP prefix ranges per state, for FMT-07 (a WARN-severity rule by
 * default). This is a reasonable approximation for catching gross mismatches (an Illinois ZIP
 * claimed as California), not a certified USPS lookup - the real ZIP+4 database is large and
 * licensed, out of scope for this phase.
 */
final class UsZipStateRanges {

    static final Map<String, List<int[]>> RANGES = Map.ofEntries(
            Map.entry("AL", List.of(new int[] {350, 369})),
            Map.entry("AK", List.of(new int[] {995, 999})),
            Map.entry("AZ", List.of(new int[] {850, 865})),
            Map.entry("AR", List.of(new int[] {716, 729})),
            Map.entry("CA", List.of(new int[] {900, 961})),
            Map.entry("CO", List.of(new int[] {800, 816})),
            Map.entry("CT", List.of(new int[] {60, 69})),
            Map.entry("DE", List.of(new int[] {197, 199})),
            Map.entry("DC", List.of(new int[] {200, 205})),
            Map.entry("FL", List.of(new int[] {320, 349})),
            Map.entry("GA", List.of(new int[] {300, 319}, new int[] {398, 399})),
            Map.entry("HI", List.of(new int[] {967, 968})),
            Map.entry("ID", List.of(new int[] {832, 838})),
            Map.entry("IL", List.of(new int[] {600, 629})),
            Map.entry("IN", List.of(new int[] {460, 479})),
            Map.entry("IA", List.of(new int[] {500, 528})),
            Map.entry("KS", List.of(new int[] {660, 679})),
            Map.entry("KY", List.of(new int[] {400, 427})),
            Map.entry("LA", List.of(new int[] {700, 714})),
            Map.entry("ME", List.of(new int[] {39, 49})),
            Map.entry("MD", List.of(new int[] {206, 219})),
            Map.entry("MA", List.of(new int[] {10, 27}, new int[] {55, 55})),
            Map.entry("MI", List.of(new int[] {480, 499})),
            Map.entry("MN", List.of(new int[] {550, 567})),
            Map.entry("MS", List.of(new int[] {386, 397})),
            Map.entry("MO", List.of(new int[] {630, 658})),
            Map.entry("MT", List.of(new int[] {590, 599})),
            Map.entry("NE", List.of(new int[] {680, 693})),
            Map.entry("NV", List.of(new int[] {889, 898})),
            Map.entry("NH", List.of(new int[] {30, 38})),
            Map.entry("NJ", List.of(new int[] {70, 89})),
            Map.entry("NM", List.of(new int[] {870, 884})),
            Map.entry("NY", List.of(new int[] {100, 149})),
            Map.entry("NC", List.of(new int[] {270, 289})),
            Map.entry("ND", List.of(new int[] {580, 588})),
            Map.entry("OH", List.of(new int[] {430, 459})),
            Map.entry("OK", List.of(new int[] {730, 749})),
            Map.entry("OR", List.of(new int[] {970, 979})),
            Map.entry("PA", List.of(new int[] {150, 196})),
            Map.entry("RI", List.of(new int[] {28, 29})),
            Map.entry("SC", List.of(new int[] {290, 299})),
            Map.entry("SD", List.of(new int[] {570, 577})),
            Map.entry("TN", List.of(new int[] {370, 385})),
            Map.entry("TX", List.of(new int[] {750, 799}, new int[] {885, 885})),
            Map.entry("UT", List.of(new int[] {840, 847})),
            Map.entry("VT", List.of(new int[] {50, 59})),
            Map.entry("VA", List.of(new int[] {220, 246})),
            Map.entry("WA", List.of(new int[] {980, 994})),
            Map.entry("WV", List.of(new int[] {247, 268})),
            Map.entry("WI", List.of(new int[] {530, 549})),
            Map.entry("WY", List.of(new int[] {820, 831})),
            Map.entry("PR", List.of(new int[] {6, 9})));

    static boolean isValid(String zip, String state) {
        if (zip == null || state == null || zip.length() < 3) {
            return true;
        }
        List<int[]> ranges = RANGES.get(state.toUpperCase(java.util.Locale.ROOT));
        if (ranges == null) {
            return true; // unknown state code: let FMT-04-style checks elsewhere catch that
        }
        int prefix;
        try {
            prefix = Integer.parseInt(zip.substring(0, 3));
        } catch (NumberFormatException e) {
            return false;
        }
        return ranges.stream().anyMatch(r -> prefix >= r[0] && prefix <= r[1]);
    }

    private UsZipStateRanges() {
    }
}
