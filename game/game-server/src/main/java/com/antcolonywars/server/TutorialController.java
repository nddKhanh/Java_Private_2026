package com.antcolonywars.server;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Starts or continues the offline tutorial; no account is needed. */
@RestController
@RequestMapping("/api/tutorial")
public final class TutorialController {
    private final TutorialService tutorialService;

    public TutorialController(TutorialService tutorialService) {
        this.tutorialService = tutorialService;
    }

    /** matchId and token are what this browser got before; restart drops that tutorial and starts over. */
    @PostMapping
    public TutorialService.Started start(@RequestBody(required = false) StartRequest request) {
        StartRequest body = request == null ? new StartRequest(null, null, false) : request;
        return tutorialService.start(body.matchId(), body.token(), body.restart());
    }

    public record StartRequest(String matchId, String token, boolean restart) {
    }
}
