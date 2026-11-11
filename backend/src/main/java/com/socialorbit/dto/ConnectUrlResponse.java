package com.socialorbit.dto;

public class ConnectUrlResponse {

    private String authUrl;

    public ConnectUrlResponse() {
    }

    public ConnectUrlResponse(String authUrl) {
        this.authUrl = authUrl;
    }

    public String getAuthUrl() {
        return authUrl;
    }

    public void setAuthUrl(String authUrl) {
        this.authUrl = authUrl;
    }
}
