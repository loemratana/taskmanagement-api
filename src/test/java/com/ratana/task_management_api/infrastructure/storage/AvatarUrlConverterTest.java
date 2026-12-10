package com.ratana.task_management_api.infrastructure.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarUrlConverterTest {

    private static final String PUBLIC = "http://170.70.8.50:9000";
    private static final String BUCKET = "taskmanagement";

    @Test
    @DisplayName("An avatar stored under an old host is served from the current public endpoint")
    void rehostsOldAvatarHosts() {
        assertThat(AvatarUrlConverter.rehost("http://localhost:9100/taskmanagement/avatars/a.png", PUBLIC, BUCKET))
                .isEqualTo("http://170.70.8.50:9000/taskmanagement/avatars/a.png");
        assertThat(AvatarUrlConverter.rehost("http://172.17.5.72:9100/taskmanagement/avatars/2026/b.jpg", PUBLIC + "/", BUCKET))
                .isEqualTo("http://170.70.8.50:9000/taskmanagement/avatars/2026/b.jpg");
    }

    @Test
    @DisplayName("External pictures, other folders and null are left alone")
    void leavesOtherUrlsAlone() {
        assertThat(AvatarUrlConverter.rehost("https://lh3.googleusercontent.com/a/photo.jpg", PUBLIC, BUCKET))
                .isEqualTo("https://lh3.googleusercontent.com/a/photo.jpg");
        assertThat(AvatarUrlConverter.rehost("http://localhost:9100/taskmanagement/submissions/x.png", PUBLIC, BUCKET))
                .isEqualTo("http://localhost:9100/taskmanagement/submissions/x.png");
        assertThat(AvatarUrlConverter.rehost(null, PUBLIC, BUCKET)).isNull();
    }

    @Test
    @DisplayName("Writes store the URL as given")
    void writesUnchanged() {
        AvatarUrlConverter converter = new AvatarUrlConverter(
                new MinioProperties("http://minio:9000", PUBLIC, "key", "secret", BUCKET, "us-east-1"));
        assertThat(converter.convertToDatabaseColumn("http://localhost:9100/taskmanagement/avatars/a.png"))
                .isEqualTo("http://localhost:9100/taskmanagement/avatars/a.png");
        assertThat(converter.convertToEntityAttribute("http://localhost:9100/taskmanagement/avatars/a.png"))
                .isEqualTo("http://170.70.8.50:9000/taskmanagement/avatars/a.png");
    }
}
