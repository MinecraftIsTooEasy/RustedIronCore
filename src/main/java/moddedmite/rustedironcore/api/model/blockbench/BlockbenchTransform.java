package moddedmite.rustedironcore.api.model.blockbench;

public record BlockbenchTransform(
        BlockbenchVector position,
        BlockbenchQuaternion rotation,
        BlockbenchVector scale,
        boolean globalRotation) {

}
