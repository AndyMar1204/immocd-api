package cd.immo.api.storage;

import cd.immo.api.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageServiceTest {

    private final ImageService service = new ImageService();

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void resizesToJpegAndCreatesThumbnail() throws IOException {
        MockMultipartFile file = new MockMultipartFile("files", "photo.png", "image/png", png(3200, 1600));

        ImageService.ProcessedImage result = service.process(file, 1600, 400);

        assertThat(result.width()).isEqualTo(1600);
        assertThat(result.height()).isEqualTo(800);
        assertThat(result.content()[0] & 0xFF).isEqualTo(0xFF); // signature JPEG
        assertThat(result.content()[1] & 0xFF).isEqualTo(0xD8);
        BufferedImage thumb = ImageIO.read(new ByteArrayInputStream(result.thumbnail()));
        assertThat(Math.max(thumb.getWidth(), thumb.getHeight())).isEqualTo(400);
    }

    @Test
    void neverUpscalesSmallImages() throws IOException {
        MockMultipartFile file = new MockMultipartFile("files", "petite.png", "image/png", png(300, 200));

        ImageService.ProcessedImage result = service.process(file, 1600, null);

        assertThat(result.width()).isEqualTo(300);
        assertThat(result.height()).isEqualTo(200);
        assertThat(result.thumbnail()).isNull();
    }

    @Test
    void rejectsContentThatIsNotTheDeclaredImage() {
        MockMultipartFile file = new MockMultipartFile("files", "faux.jpg", "image/jpeg", "<?php echo 1; ?>".getBytes());

        assertThatThrownBy(() -> service.process(file, 1600, 400))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ne correspond pas");
    }

    @Test
    void rejectsUnsupportedType() {
        MockMultipartFile file = new MockMultipartFile("files", "doc.pdf", "application/pdf", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> service.process(file, 1600, 400)).isInstanceOf(BadRequestException.class);
    }
}
