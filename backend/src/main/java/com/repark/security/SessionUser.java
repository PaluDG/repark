package com.repark.security;
import java.io.Serializable;
import java.util.UUID;
public record SessionUser(UUID id,String name,String role) implements Serializable {}
