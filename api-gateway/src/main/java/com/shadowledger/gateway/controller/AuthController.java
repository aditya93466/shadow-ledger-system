package com.shadowledger.gateway.controller;

import java.util.List;

import javax.crypto.SecretKey;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.jsonwebtoken.Jwts;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final SecretKey key;

    public AuthController(SecretKey key) {
        this.key = key;
    }

    @PostMapping("/token")
    public String token(@RequestParam String user,
            @RequestParam String role) {

        return Jwts.builder()
                .setSubject(user)
                .claim("roles", List.of(role))
                .signWith(key, io.jsonwebtoken.SignatureAlgorithm.HS256)
                .compact();
    }
}
