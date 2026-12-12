package it.antoniogiudice.ktm690dash;

public final class CompactDashTest {
    public static void main(String[] args) {
        for (int mask = 0; mask <= CompactDash.ALL; mask++) {
            int count = 0;
            for (int field = 0; field < CompactDash.COUNT; field++)
                if (CompactDash.visible(mask, field)) count++;
            if (count != Integer.bitCount(mask)) throw new AssertionError("Visibility mismatch");
            if (CompactDash.adaptive(false, mask) || CompactDash.adaptive(true, mask) != (mask != CompactDash.ALL))
                throw new AssertionError("Only a partial selection uses the adaptive layout");
            if ((CompactDash.auxiliary(mask, true) & (1 << CompactDash.AIR)) != 0)
                throw new AssertionError("Retro 7 has no intake temperature");
            if (CompactDash.focus(false, mask) || CompactDash.focus(true, mask) != (mask == 0))
                throw new AssertionError("Only an explicitly empty compact layout can enlarge speed/gear");
        }
        if (CompactDash.DEFAULTS != CompactDash.ALL)
            throw new AssertionError("Default must preserve all elements in place");
        if (!CompactDash.demoButton(true, false) || CompactDash.demoButton(true, true)
                || CompactDash.demoButton(false, false))
            throw new AssertionError("Quick Demo is Global only and hidden when OBD connects");
        System.out.println("Compact visibility, focus and Demo checks passed");
    }
}
