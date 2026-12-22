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
        map.getModel().displayModel.setBackgroundColor(MapScene.initialNight(activity) ? 0xff091b34 : 0xffeeeeef);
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

    static int load(MapView map, MapPacks packs, Consumer<File> unreadable) {
        MultiMapDataStore maps = new MultiMapDataStore(MultiMapDataStore.DataPolicy.RETURN_FIRST);
        int count = 0;
        File[] files=packs.files(".map");
        Arrays.sort(files,(a,b)->Long.compare(b.length(),a.length()));
        boolean austria=false;
        for (File file : files) {
            if (austria && file.getName().startsWith("at_")) continue;
            try {
                MapFile reader = new MapFile(file);
                maps.addMapDataStore(reader,false,false);
                if (file.getName().equals("europe_austria.map")) austria=true;
                if (count++ == 0) map.setCenter(reader.boundingBox().getCenterPoint());
            } catch (RuntimeException bad) {
                unreadable.accept(file);
            }
        }
        if (count > 0) {
            map.getLayerManager().getLayers().add(AndroidUtil.createTileRendererLayer(
                new org.mapsforge.map.layer.cache.InMemoryTileCache(48),
                map.getModel().mapViewPosition,maps,MapScene.initialNight(map.getContext())
                ? new org.mapsforge.map.android.rendertheme.AssetsRenderTheme(map.getResources().getAssets(),"","night.xml")
                : MapsforgeThemes.DEFAULT));
        } else maps.close();
        return count;
    }
}
