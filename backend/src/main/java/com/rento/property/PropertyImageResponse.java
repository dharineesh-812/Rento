package com.rento.property;

public record PropertyImageResponse(Long id, String url, String contentType, int position) {

    public static PropertyImageResponse from(PropertyImage image) {
        return new PropertyImageResponse(
                image.getId(),
                "/api/v1/properties/" + image.getPropertyId() + "/images/" + image.getId(),
                image.getContentType(),
                image.getPosition()
        );
    }
}
