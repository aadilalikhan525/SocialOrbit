package com.socialorbit.dto;

public record MediaUploadResponse(
    String url,
    String filename,
    long size,
    String contentType
) {}
