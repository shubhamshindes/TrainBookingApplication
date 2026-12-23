package com.example.IRCTC.dto;

public class PasswordResetRequestDto {
    private String email;
    private String channel;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}
