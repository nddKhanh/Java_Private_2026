package com.antcolonywars.server;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Set by the online profile: closes the sample matches, approves spectators and limits requests. */
@ConfigurationProperties("game.online")
public record OnlineProperties(boolean enabled) {
}
