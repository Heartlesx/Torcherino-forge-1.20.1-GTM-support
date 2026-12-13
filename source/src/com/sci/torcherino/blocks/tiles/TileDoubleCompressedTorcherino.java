package com.sci.torcherino.blocks.tiles;

import com.sci.torcherino.blocks.tiles.TileTorcherino;

public class TileDoubleCompressedTorcherino
extends TileTorcherino {
    @Override
    protected int speed(int base) {
        return base * 81;
    }
}

