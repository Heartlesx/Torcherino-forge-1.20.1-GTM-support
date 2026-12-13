package com.sci.torcherino.blocks.tiles;

import com.sci.torcherino.blocks.tiles.TileTorcherino;

public final class TileCompressedTorcherino
extends TileTorcherino {
    @Override
    protected int speed(int base) {
        return base * 9;
    }
}

