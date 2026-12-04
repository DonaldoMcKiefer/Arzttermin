package com.kiefer.arzttermin.web;

import com.kiefer.arzttermin.service.PracticeAccess;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping(PracticeTrainingMediaController.MEDIA_BASE_PATH)
public class PracticeTrainingMediaController {

    public static final String MEDIA_BASE_PATH = "/practice/schulung/medien";
    private static final String CSV_LESSON = "training/csv-import/";
    private static final Map<String, MediaType> CSV_LESSON_ASSETS = Map.of(
            "video.mp4", MediaType.parseMediaType("video/mp4"),
            "poster.jpg", MediaType.IMAGE_JPEG,
            "untertitel-de.vtt", MediaType.parseMediaType("text/vtt;charset=UTF-8"),
            "uebung.csv", MediaType.parseMediaType("text/csv;charset=UTF-8"));

    private final PracticeAccess practiceAccess;

    public PracticeTrainingMediaController(PracticeAccess practiceAccess) {
        this.practiceAccess = practiceAccess;
    }

    @GetMapping("/csv-import/{filename}")
    public ResponseEntity<Resource> csvImportAsset(@PathVariable String filename) {
        practiceAccess.requirePracticeId();
        MediaType contentType = CSV_LESSON_ASSETS.get(filename);
        if (contentType == null) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new ClassPathResource(CSV_LESSON + filename);
        if (!resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(contentType);
        if ("uebung.csv".equals(filename)) {
            response.header(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename("csv-import-uebung.csv").build().toString());
        }
        // Spring MVC serves byte ranges for repeatable resources, allowing native video seeking.
        return response.body(resource);
    }
}
