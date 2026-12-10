package com.ratana.task_management_api.infrastructure.storage;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Avatars are stored as full public URLs, so a stored URL keeps whatever MINIO_PUBLIC_ENDPOINT was
 * set when it was uploaded (localhost, an old LAN IP...). On read this rebuilds any URL that points
 * into our bucket's avatars/ folder with the current public endpoint, so changing the endpoint fixes
 * every existing avatar. Other URLs (external pictures) are returned unchanged; writes store as given.
 *
 * Hibernate creates converters through Spring (Spring Boot's SpringBeanContainer), so the properties
 * are injected.
 */
@Converter
public class AvatarUrlConverter implements AttributeConverter<String, String> {

    private static final String AVATAR_DIRECTORY = "avatars/";

    private final MinioProperties properties;

    public AvatarUrlConverter(MinioProperties properties) {
        this.properties = properties;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute;
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return rehost(dbData, properties.publicEndpoint(), properties.bucket());
    }

    /** The stored URL with its host swapped for {@code publicEndpoint} when it is one of our avatars. */
    static String rehost(String storedUrl, String publicEndpoint, String bucket) {
        if (storedUrl == null || publicEndpoint == null || bucket == null) {
            return storedUrl;
        }
        String marker = "/" + bucket + "/" + AVATAR_DIRECTORY;
        int at = storedUrl.indexOf(marker);
        if (at < 0) {
            return storedUrl;
        }
        String endpoint = publicEndpoint.endsWith("/")
                ? publicEndpoint.substring(0, publicEndpoint.length() - 1)
                : publicEndpoint;
        return endpoint + storedUrl.substring(at);
    }
}
