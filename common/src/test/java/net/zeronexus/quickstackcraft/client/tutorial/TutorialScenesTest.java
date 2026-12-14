package net.zeronexus.quickstackcraft.client.tutorial;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TutorialScenesTest {

    @Test
    void chaptersFollowThePlayerWorkflowAndLeaveReadingTime() {
        var chapters = TutorialScenes.all();

        assertEquals(5, chapters.size());
        assertEquals(54.0D, chapters.get(0).durationSeconds());
        assertEquals(48.0D, chapters.get(1).durationSeconds());
        assertEquals(36.0D, chapters.get(2).durationSeconds());
        assertEquals(35.0D, chapters.get(3).durationSeconds());
        assertEquals(40.0D, chapters.get(4).durationSeconds());
        assertEquals(18, TutorialScenes.restockStart());
        assertEquals(36, TutorialScenes.dumpStart());
        assertEquals(20, TutorialScenes.buttonsStart());
    }
}
