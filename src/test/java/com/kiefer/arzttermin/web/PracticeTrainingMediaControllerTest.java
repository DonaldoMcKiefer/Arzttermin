package com.kiefer.arzttermin.web;

import com.kiefer.arzttermin.service.PracticeAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PracticeTrainingMediaControllerTest {

    private static final String CSV_LESSON = PracticeTrainingMediaController.MEDIA_BASE_PATH + "/csv-import/";

    private PracticeAccess practiceAccess;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        practiceAccess = mock(PracticeAccess.class);
        mvc = MockMvcBuilders.standaloneSetup(new PracticeTrainingMediaController(practiceAccess)).build();
    }

    @Test
    void servesByteRangesForVideoSeekingAndChecksAccessForHeadRequests() throws Exception {
        byte[] bytes = mvc.perform(get(CSV_LESSON + "video.mp4").header(HttpHeaders.RANGE, "bytes=0-31"))
                .andExpect(status().isPartialContent())
                .andExpect(content().contentType("video/mp4"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, startsWith("bytes 0-31/")))
                .andReturn().getResponse().getContentAsByteArray();
        assertEquals(32, bytes.length);

        mvc.perform(head(CSV_LESSON + "video.mp4"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"));

        verify(practiceAccess, times(2)).requirePracticeId();
    }

    @Test
    void exposesTheCsvAsAnAttachmentAndLimitsThePathsToTheLessonFiles() throws Exception {
        mvc.perform(get(CSV_LESSON + "uebung.csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"csv-import-uebung.csv\""));

        mvc.perform(get(CSV_LESSON + "application.properties"))
                .andExpect(status().isNotFound());

        verify(practiceAccess, times(2)).requirePracticeId();
    }
}
