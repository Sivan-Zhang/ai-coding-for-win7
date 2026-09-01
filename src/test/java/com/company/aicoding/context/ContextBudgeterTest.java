package com.company.aicoding.context;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class ContextBudgeterTest {
    @Test
    public void preservesHeadAndTailWhenContextIsTooLarge() {
        String source = "HEAD-" + repeat("x", 300) + "-TAIL";
        String result = ContextBudgeter.fit(source, 140);

        assertTrue(result.length() <= 140);
        assertTrue(result.startsWith("HEAD-"));
        assertTrue(result.endsWith("-TAIL"));
    }

    @Test
    public void keepsShortContextUnchanged() {
        assertTrue("hello".equals(ContextBudgeter.fit("hello", 100)));
    }

    @Test
    public void keepsTaskHeaderAndNewestAgentObservationSections() {
        String source = "Intent: modify\n"
                + "\n--- turn 1 action=readFiles ---\nold observation\n"
                + "\n--- turn 2 action=searchText ---\nnew observation\n";

        String result = ContextBudgeter.fitAgentObservations(source, 105);

        assertTrue(result.contains("Intent: modify"));
        assertTrue(result.contains("new observation"));
    }

    private String repeat(String value, int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }
}
