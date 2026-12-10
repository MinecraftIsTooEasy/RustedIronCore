package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.Block;
import net.minecraft.TileEntity;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Objects;

/**
 * Predicate matching a single block cell during multiblock validation.
 */
@FunctionalInterface
public interface BlockMatcher {

    @FunctionalInterface
    interface MatchAction {
        void accept(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context);
    }

    @FunctionalInterface
    interface WorldBlockPredicate {
        boolean test(World world, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context);
    }

    boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context);

    default String describe() {
        return "custom";
    }

    default BlockMatcher described(String description) {
        Objects.requireNonNull(description, "description");
        BlockMatcher self = this;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return self.test(view, x, y, z, blockId, meta, tileEntity, context);
            }

            @Override
            public String describe() {
                return description;
            }
        };
    }

    default BlockMatcher onMatch(MatchAction action) {
        Objects.requireNonNull(action, "action");
        BlockMatcher self = this;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                if (!self.test(view, x, y, z, blockId, meta, tileEntity, context)) {
                    return false;
                }
                action.accept(view, x, y, z, blockId, meta, tileEntity, context);
                return true;
            }

            @Override
            public String describe() {
                return self.describe();
            }
        };
    }

    default BlockMatcher and(BlockMatcher other) {
        Objects.requireNonNull(other, "other");
        BlockMatcher self = this;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return self.test(view, x, y, z, blockId, meta, tileEntity, context)
                        && other.test(view, x, y, z, blockId, meta, tileEntity, context);
            }

            @Override
            public String describe() {
                return "(" + self.describe() + " AND " + other.describe() + ")";
            }
        };
    }

    default BlockMatcher or(BlockMatcher other) {
        Objects.requireNonNull(other, "other");
        BlockMatcher self = this;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return self.test(view, x, y, z, blockId, meta, tileEntity, context)
                        || other.test(view, x, y, z, blockId, meta, tileEntity, context);
            }

            @Override
            public String describe() {
                return "(" + self.describe() + " OR " + other.describe() + ")";
            }
        };
    }

    default BlockMatcher negate() {
        BlockMatcher self = this;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return !self.test(view, x, y, z, blockId, meta, tileEntity, context);
            }

            @Override
            public String describe() {
                return "NOT(" + self.describe() + ")";
            }
        };
    }

    static BlockMatcher any() {
        return ANY;
    }

    static BlockMatcher air() {
        return AIR;
    }

    static BlockMatcher nonAir() {
        return NON_AIR;
    }

    static BlockMatcher blockId(int id) {
        String label = "block#" + id;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return blockId == id;
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher blockId(int id, int expectedMeta) {
        String label = "block#" + id + ":" + expectedMeta;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return blockId == id && meta == expectedMeta;
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher blockIds(int... ids) {
        Objects.requireNonNull(ids, "ids");
        int[] copy = Arrays.copyOf(ids, ids.length);
        String label = "blocks" + Arrays.toString(copy);
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                for (int candidate : copy) {
                    if (blockId == candidate) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher block(Block block) {
        Objects.requireNonNull(block, "block");
        int targetId = block.blockID;
        String label = "block#" + targetId;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return blockId == targetId;
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher block(Block block, int expectedMeta) {
        Objects.requireNonNull(block, "block");
        int targetId = block.blockID;
        String label = "block#" + targetId + ":" + expectedMeta;
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return blockId == targetId && meta == expectedMeta;
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher blocks(Block... blocks) {
        Objects.requireNonNull(blocks, "blocks");
        int[] ids = new int[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            ids[i] = Objects.requireNonNull(blocks[i], "block[" + i + "]").blockID;
        }
        return blockIds(ids);
    }

    static BlockMatcher tileEntity(Class<? extends TileEntity> type) {
        Objects.requireNonNull(type, "type");
        String label = "tileEntity(" + type.getSimpleName() + ")";
        return new BlockMatcher() {
            @Override
            public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
                return type.isInstance(tileEntity);
            }

            @Override
            public String describe() {
                return label;
            }
        };
    }

    static BlockMatcher ofWorld(WorldBlockPredicate predicate) {
        Objects.requireNonNull(predicate, "predicate");
        return (view, x, y, z, blockId, meta, tileEntity, context) -> {
            World world = view.world();
            return world != null && predicate.test(world, x, y, z, blockId, meta, tileEntity, context);
        };
    }

    BlockMatcher ANY = new BlockMatcher() {
        @Override
        public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
            return true;
        }

        @Override
        public String describe() {
            return "any";
        }
    };

    BlockMatcher AIR = new BlockMatcher() {
        @Override
        public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
            return blockId == 0;
        }

        @Override
        public String describe() {
            return "air";
        }
    };

    BlockMatcher NON_AIR = new BlockMatcher() {
        @Override
        public boolean test(BlockView view, int x, int y, int z, int blockId, int meta, @Nullable TileEntity tileEntity, MatchContext context) {
            return blockId != 0;
        }

        @Override
        public String describe() {
            return "non-air";
        }
    };
}
