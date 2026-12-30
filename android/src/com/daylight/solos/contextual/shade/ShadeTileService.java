package com.daylight.solos.contextual.shade;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Stock Android Quick Settings tile entrypoint so DC-1 users can also summon the
 * Sol:OS Split Contextual Quick Settings shade in one tap from the system tile bar.
 */
public class ShadeTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setLabel("Contextual QS");
            tile.updateTile();
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_TOGGLE_SHADE);
    }
}
