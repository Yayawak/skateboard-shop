package com.skateshop.storage.web;

import com.skateshop.common.error.NotFoundException;
import com.skateshop.storage.application.FileStorage;
import com.skateshop.storage.application.FileTypeSniffer;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves public files (product images, banners, brand logos). Private files never go through here. */
@Controller
class MediaController {

    private final FileStorage storage;

    MediaController(FileStorage storage) {
        this.storage = storage;
    }

    @GetMapping("/media/public/**")
    ResponseEntity<Resource> publicFile(HttpServletRequest request) {
        String key = request.getRequestURI().substring("/media/".length());
        if (!FileStorage.isPublicKey(key) || key.contains("..")) {
            throw new NotFoundException("file");
        }
        Resource resource = storage.load(key);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .contentType(MediaType.parseMediaType(FileTypeSniffer.contentTypeForKey(key)))
                .body(resource);
    }
}
