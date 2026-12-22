package at.mlautner.morlidrive;

import android.app.Activity;
import java.io.File;
import java.util.Arrays;
import java.util.function.Consumer;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MultiMapDataStore;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;

/** Each screen owns its renderer and readers. All use the same local map packs. */
final class OfflineBasemap {
    private static boolean initialized;

    static synchronized MapView create(Activity activity) {
        if (!initialized) {
            AndroidGraphicFactory.createInstance(activity.getApplication());
            initialized = true;
        }
        MapView map = new MapView(activity);
        map.setBuiltInZoomControls(false);
        return map;
    }

    static String revision(MapPacks packs) {
        File[] files = packs.files(".map");
        Arrays.sort(files);
        StringBuilder key = new StringBuilder();
        for (File file : files)
            key.append(file.getName()).append(':').append(file.length()).append(':').append(file.lastModified());
        return key.toString();
    }

    static int load(MapView map, MapPacks packs, String cache, Consumer<File> unreadable) {
        MultiMapDataStore maps = new MultiMapDataStore(MultiMapDataStore.DataPolicy.RETURN_FIRST);
        int count = 0;
        for (File file : packs.files(".map")) {
            try {
                MapFile reader = new MapFile(file);
                maps.addMapDataStore(reader,false,false);
                if (count++ == 0) map.setCenter(reader.boundingBox().getCenterPoint());
            } catch (RuntimeException bad) {
                unreadable.accept(file);
            }
        }
        if (count > 0) {
            map.getLayerManager().getLayers().add(AndroidUtil.createTileRendererLayer(
                AndroidUtil.createTileCache(map.getContext(),cache,map.getModel().displayModel.getTileSize(),1f,1.3),
                map.getModel().mapViewPosition,maps,MapsforgeThemes.DEFAULT));
        } else maps.close();
        return count;
    }
}
