package moddedmite.rustedironcore.api.model.blockbench;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

import javax.imageio.ImageIO;

@FunctionalInterface
public interface BlockbenchImageProvider {

    BlockbenchImage load(BlockbenchTexture texture);

    BlockbenchImageProvider EMBEDDED =
            texture -> {
                if (!texture.source().startsWith("data:image/"))
                    throw new IllegalArgumentException(
                            "Texture-derived geometry requires an image provider: "
                                    + texture.name());
                try (var stream =
                             new ByteArrayInputStream(
                                     Base64.getDecoder()
                                             .decode(
                                                     texture.source()
                                                             .substring(
                                                                     texture.source().indexOf(',')
                                                                             + 1)))) {
                    var image = ImageIO.read(stream);
                    if (image == null) throw new IOException("Invalid image");
                    return new BlockbenchImage(
                            image.getWidth(),
                            image.getHeight(),
                            image.getRGB(
                                    0,
                                    0,
                                    image.getWidth(),
                                    image.getHeight(),
                                    null,
                                    0,
                                    image.getWidth()));
                } catch (IOException invalid) {
                    throw new IllegalArgumentException("Cannot read " + texture.name(), invalid);
                }
            };
}
