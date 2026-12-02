package com.antcolonywars.server;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Starts or continues a match against the computer; no account is needed. */
@RestController
@RequestMapping("/api/bot-match")
public final class BotMatchController {
    private final BotMatchService botMatchService;

    public BotMatchController(BotMatchService botMatchService) {
        this.botMatchService = botMatchService;
    }

    /** matchId and token are what this browser got before; difficulty is EASY, NORMAL or HARD. */
    @PostMapping
    public BotMatchService.Started start(@RequestBody(required = false) StartRequest request) {
        StartRequest body = request == null ? new StartRequest(null, null, null, false) : request;
        return botMatchService.start(body.matchId(), body.token(), body.difficulty(), body.restart());
    }

    public record StartRequest(String matchId, String token, String difficulty, boolean restart) {
    }
}
