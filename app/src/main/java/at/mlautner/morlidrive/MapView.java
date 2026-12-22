package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class MapView extends android.view.View {
    private final java.util.Set<String> busy;
    private final java.io.File cache;
    private double centerLat;
    private double centerLon;
    private final MapControls.Drag drag = new MapControls.Drag();
    private float dragX;
    private float dragY;
    private TripEngine.Fix fix;
    private boolean follow;
    private CenterButton centerButton;

    void attachCenter(android.widget.FrameLayout parent, Runnable request) {
        centerButton = CenterButton.attach(parent, () -> {
            followGps();
            request.run();
        });
        centerButton.setSelected(follow);
    }
    private final android.graphics.Path line;
    private org.json.JSONArray marks;
    private final String offlineCredit;
    private boolean offlineOnly;
    private final java.io.File pack;
    private final android.graphics.Paint paint;
    private final java.util.concurrent.ExecutorService pool;
    private final java.util.HashMap<String, Long> retry;
    private final android.graphics.RectF tileBounds;
    private final android.util.LruCache<String, android.graphics.Bitmap> tiles;
    private final java.util.ArrayList<TripEngine.Fix> trace;
    private boolean userZoom;
    private int zoom;

    MapView(android.content.Context context) {
        super(context);
        this.paint = new android.graphics.Paint(3);
        this.line = new android.graphics.Path();
        this.tileBounds = new android.graphics.RectF();
        this.pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        this.busy = new java.util.HashSet();
        this.retry = new java.util.HashMap<>();
        this.tiles = new android.util.LruCache<String, android.graphics.Bitmap>(12582912) { // from class: MapView.1
            /* JADX INFO: Access modifiers changed from: protected */
            @Override // android.util.LruCache
            public int sizeOf(String str, android.graphics.Bitmap bitmap) {
                return bitmap.getByteCount();
            }
        };
        this.trace = new java.util.ArrayList<>();
        this.marks = new org.json.JSONArray();
        this.follow = true;
        java.io.File file = new java.io.File(context.getCacheDir(), "maptiles");
        this.cache = file;
        file.mkdirs();
        java.io.File file2 = OfflineTiles.file(context);
        this.pack = file2;
        this.offlineCredit = OfflineTiles.attribution(file2);
        this.zoom = OfflineTiles.initialZoom(file2, false);
        double[] dArrCenter = OfflineTiles.center(file2);
        this.centerLat = dArrCenter[0];
        this.centerLon = dArrCenter[1];
        setContentDescription("Karte");
    }

    void setOfflineOnly(boolean z) {
        this.offlineOnly = z;
        if (z) {
            this.tiles.evictAll();
        }
        this.retry.clear();
        invalidate();
    }

    void setMarks(org.json.JSONArray jSONArray) {
        this.marks = jSONArray;
        invalidate();
    }

    void focus(double d, double d2) {
        this.centerLat = d;
        this.centerLon = d2;
        this.follow = false;
        if (!this.userZoom) {
            this.zoom = OfflineTiles.initialZoom(this.pack, true);
        }
        invalidate();
    }

    void followGps() {
        this.follow = true;
        if (centerButton != null) centerButton.setSelected(true);
        TripEngine.Fix fix = this.fix;
        if (fix != null) {
            this.centerLat = fix.lat;
            this.centerLon = this.fix.lon;
        }
        invalidate();
    }

    void update(TripEngine.Fix fix, boolean z) {
        TripEngine.Fix fix2;
        if (fix != null && ((fix2 = this.fix) == null || fix2.mono != fix.mono)) {
            if (z) {
                this.trace.add(fix);
                if (this.trace.size() > 3000) {
                    this.trace.remove(0);
                }
            } else {
                this.trace.clear();
            }
            if (this.follow) {
                if (this.fix == null && !this.userZoom) {
                    this.zoom = OfflineTiles.initialZoom(this.pack, true);
                }
                this.centerLat = fix.lat;
                this.centerLon = fix.lon;
            }
            this.fix = fix;
        }
        invalidate();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public void zoom(int i) {
        this.userZoom = true;
        this.zoom = Math.max(0, Math.min(20, this.zoom + i));
        invalidate();
    }

    private double size() {
        return ((double) (1 << this.zoom)) * 256.0d;
    }

    private double x(double d) {
        return ((d + 180.0d) * size()) / 360.0d;
    }

    private double y(double d) {
        double radians = Math.toRadians(Math.max(-85.0d, Math.min(85.0d, d)));
        return ((1.0d - (Math.log(Math.tan(radians) + (1.0d / Math.cos(radians))) / 3.141592653589793d)) * size()) / 2.0d;
    }

    @Override // android.view.View
    public boolean onTouchEvent(android.view.MotionEvent motionEvent) {
        boolean moved = drag.moved(this,motionEvent);
        if (motionEvent.getActionMasked() == 0) {
            this.dragX = motionEvent.getX();
            this.dragY = motionEvent.getY();
            return true;
        }
        if (motionEvent.getActionMasked() == 2) {
            if (!moved) return true;
            double dX = (x(this.centerLon) + ((double) this.dragX)) - ((double) motionEvent.getX());
            double dMax = Math.max(0.0d, Math.min(size(), (y(this.centerLat) + ((double) this.dragY)) - ((double) motionEvent.getY())));
            this.centerLon = (((((dX / size()) % 1.0d) + 1.0d) % 1.0d) * 360.0d) - 180.0d;
            this.centerLat = Math.toDegrees(Math.atan(Math.sinh((1.0d - ((dMax * 2.0d) / size())) * 3.141592653589793d)));
            this.dragX = motionEvent.getX();
            this.dragY = motionEvent.getY();
            this.follow = false;
            if (centerButton != null) centerButton.setSelected(false);
            invalidate();
            return true;
        }
        if (motionEvent.getActionMasked() != 1) {
            return motionEvent.getActionMasked() == 3;
        }
        performClick();
        return true;
    }

    @Override // android.view.View
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override // android.view.View
    protected void onDraw(android.graphics.Canvas canvas) {
        int i;
        int i2;
        super.onDraw(canvas);
        canvas.drawColor(0xff102338);
        float density = getResources().getDisplayMetrics().density;
        paint.setColor(0xff183149);
        paint.setStrokeWidth(density);
        float grid = 36*density;
        for (float x=0;x<getWidth();x+=grid) canvas.drawLine(x,0,x,getHeight(),paint);
        for (float y=0;y<getHeight();y+=grid) canvas.drawLine(0,y,getWidth(),y,paint);
        double dX = x(this.centerLon) - (((double) getWidth()) / 2.0d);
        double dY = y(this.centerLat) - (((double) getHeight()) / 2.0d);
        int i3 = 1 << this.zoom;
        boolean z = !this.offlineOnly && connected();
        int iFloor = (int) Math.floor(dX / 256.0d);
        while (iFloor <= (((double) getWidth()) + dX) / 256.0d) {
            int iFloor2 = (int) Math.floor(dY / 256.0d);
            while (iFloor2 <= (((double) getHeight()) + dY) / 256.0d) {
                if (iFloor2 < 0 || iFloor2 >= i3) {
                    i = iFloor2;
                    i2 = iFloor;
                } else {
                    int iFloorMod = Math.floorMod(iFloor, i3);
                    String str = this.zoom + "_" + iFloorMod + "_" + iFloor2;
                    android.graphics.Bitmap bitmap = this.tiles.get(str);
                    if (bitmap == null) {
                        i = iFloor2;
                        i2 = iFloor;
                        load(str, this.zoom, iFloorMod, iFloor2, z, this.offlineOnly);
                    } else {
                        i = iFloor2;
                        i2 = iFloor;
                        float f = (float) (((double) (i2 * 256)) - dX);
                        float f2 = (float) (((double) (i * 256)) - dY);
                        this.tileBounds.set(f, f2, f + 256.0f, 256.0f + f2);
                        canvas.drawBitmap(bitmap, (android.graphics.Rect) null, this.tileBounds, this.paint);
                    }
                }
                iFloor2 = i + 1;
                iFloor = i2;
                i3 = i3;
            }
            iFloor++;
            i3 = i3;
        }
        this.line.reset();
        for (int i4 = 0; i4 < this.trace.size(); i4++) {
            TripEngine.Fix fix = this.trace.get(i4);
            float fX = (float) (x(fix.lon) - dX);
            float fY = (float) (y(fix.lat) - dY);
            if (i4 == 0) {
                this.line.moveTo(fX, fY);
            } else {
                this.line.lineTo(fX, fY);
            }
        }
        this.paint.setColor(-8141313);
        this.paint.setStyle(android.graphics.Paint.Style.STROKE);
        this.paint.setStrokeWidth(4*density);
        canvas.drawPath(this.line, this.paint);
        this.paint.setStyle(android.graphics.Paint.Style.FILL);
        for (int i5 = 0; i5 < this.marks.length(); i5++) {
            org.json.JSONObject jSONObjectOptJSONObject = this.marks.optJSONObject(i5);
            String strOptString = jSONObjectOptJSONObject.optString("kind");
            this.paint.setColor("Radar".equals(strOptString) ? -13181 : "Gefahr".equals(strOptString) ? -22619 : -7872586);
            canvas.drawCircle((float) (x(jSONObjectOptJSONObject.optDouble("lon")) - dX), (float) (y(jSONObjectOptJSONObject.optDouble("lat")) - dY), 6*density, this.paint);
        }
        TripEngine.Fix fix2 = this.fix;
        if (fix2 != null) {
            float fX2 = (float) (x(fix2.lon) - dX);
            float fY2 = (float) (y(this.fix.lat) - dY);
            paint.setColor(0x4462dcff);
            canvas.drawCircle(fX2,fY2,23*density,paint);
            paint.setColor(0xffffffff);
            canvas.drawCircle(fX2,fY2,10*density,paint);
            paint.setColor(0xff008eed);
            canvas.drawCircle(fX2,fY2,7*density,paint);
        }
        String str2 = this.pack.isFile() ? this.offlineCredit : "";
        if (!this.offlineOnly) {
            str2 = str2.isEmpty() ? "© OpenStreetMap-Mitwirkende" : str2 + " · © OpenStreetMap-Mitwirkende";
        }
        String str3 = str2;
        this.paint.setTextSize(11*density);
        this.paint.setColor(-451930336);
        canvas.drawRect(0.0f, getHeight() - 19*density, getWidth(), getHeight(), this.paint);
        this.paint.setColor(-1051140);
        if (str3.isEmpty()) {
            str3 = "Offline · Keine Rasterkarte";
        }
        if (paint.measureText(str3)>getWidth()-16*density)
            paint.setTextSize(paint.getTextSize()*Math.max(1,getWidth()-16*density)/paint.measureText(str3));
        canvas.drawText(str3, 9*density, getHeight() - 5*density, this.paint);
    }

    private boolean connected() {
        android.net.ConnectivityManager connectivityManager = (android.net.ConnectivityManager) getContext().getSystemService(android.net.ConnectivityManager.class);
        android.net.Network activeNetwork = connectivityManager.getActiveNetwork();
        android.net.NetworkCapabilities networkCapabilities = activeNetwork == null ? null : connectivityManager.getNetworkCapabilities(activeNetwork);
        return networkCapabilities != null && networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void load(final String str, final int i, final int i2, final int i3, final boolean z, final boolean z2) {
        if (this.pool.isShutdown() || this.retry.getOrDefault(str, 0L).longValue() > System.currentTimeMillis() || !this.busy.add(str)) {
            return;
        }
        this.pool.execute(new Runnable() { // from class: MapView$$ExternalSyntheticLambda0
            @Override // Runnable
            public final void run() {
                m60lambda$load$1$atmlautnermorlidriveMapView(i, i2, i3, z2, str, z);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$load$1$at-mlautner-morlidrive-MapView, reason: not valid java name */
    /* synthetic */ void m60lambda$load$1$atmlautnermorlidriveMapView(int i, int i2, int i3, final boolean z, final String str, boolean z2) {
        android.graphics.Bitmap local = OfflineTiles.tile(this.pack, i, i2, i3);
        final android.graphics.Bitmap bitmapTile = local == null && !z ? networkTile(str, i, i2, i3, z2) : local;
        post(new Runnable() { // from class: MapView$$ExternalSyntheticLambda1
            @Override // Runnable
            public final void run() {
                m59lambda$load$0$atmlautnermorlidriveMapView(str, z, bitmapTile);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$load$0$at-mlautner-morlidrive-MapView, reason: not valid java name */
    /* synthetic */ void m59lambda$load$0$atmlautnermorlidriveMapView(String str, boolean z, android.graphics.Bitmap bitmap) {
        this.busy.remove(str);
        if (z != this.offlineOnly) {
            return;
        }
        if (bitmap != null) {
            this.tiles.put(str, bitmap);
        } else {
            this.retry.put(str, Long.valueOf(System.currentTimeMillis() + 60000));
        }
        invalidate();
    }

    private android.graphics.Bitmap networkTile(String str, int i, int i2, int i3, boolean z) {
        long j;
        java.io.File file = new java.io.File(this.cache, str + ".png");
        java.io.File file2 = new java.io.File(this.cache, str + ".expiry");
        try {
            java.io.DataInputStream dataInputStream = new java.io.DataInputStream(new java.io.FileInputStream(file2));
            try {
                j = dataInputStream.readLong();
                try {
                    dataInputStream.close();
                } catch (Exception unused) {
                }
            } catch (Throwable th) {
                try {
                    dataInputStream.close();
                    throw th;
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                    throw th;
                }
            }
        } catch (Exception unused2) {
            j = 0;
        }
        java.net.HttpURLConnection httpURLConnection = null;
        android.graphics.Bitmap bitmapDecodeFile = file.isFile() ? android.graphics.BitmapFactory.decodeFile(file.getPath()) : null;
        if (z && (bitmapDecodeFile == null || j <= System.currentTimeMillis())) {
            try {
                java.net.HttpURLConnection httpURLConnection2 = (java.net.HttpURLConnection) new java.net.URL("https://tile.openstreetmap.org/" + i + "/" + i2 + "/" + i3 + ".png").openConnection();
                try {
                    httpURLConnection2.setRequestProperty("User-Agent", "MorliDrive/0.7 (at.mlautner.morlidrive)");
                    httpURLConnection2.setConnectTimeout(6000);
                    httpURLConnection2.setReadTimeout(6000);
                    if (httpURLConnection2.getResponseCode() != 200) {
                        if (httpURLConnection2 != null) {
                            httpURLConnection2.disconnect();
                        }
                        return bitmapDecodeFile;
                    }
                    java.io.InputStream inputStream = httpURLConnection2.getInputStream();
                    try {
                        android.graphics.Bitmap bitmapDecodeStream = android.graphics.BitmapFactory.decodeStream(inputStream);
                        if (inputStream != null) {
                            inputStream.close();
                        }
                        String headerField = httpURLConnection2.getHeaderField("Cache-Control");
                        if (bitmapDecodeStream != null && (headerField == null || (!headerField.contains("no-store") && !headerField.contains("no-cache")))) {
                            long expiration = httpURLConnection2.getExpiration();
                            if (headerField != null) {
                                java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("max-age=(\\d+)").matcher(headerField);
                                if (matcher.find()) {
                                    expiration = System.currentTimeMillis() + (Long.parseLong(matcher.group(1)) * 1000);
                                }
                            }
                            java.io.FileOutputStream fileOutputStream = new java.io.FileOutputStream(file);
                            try {
                                bitmapDecodeStream.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fileOutputStream);
                                fileOutputStream.close();
                                java.io.DataOutputStream dataOutputStream = new java.io.DataOutputStream(new java.io.FileOutputStream(file2));
                                if (expiration <= 0) {
                                    try {
                                        expiration = 604800000 + System.currentTimeMillis();
                                    } catch (Throwable th3) {
                                        try {
                                            dataOutputStream.close();
                                            throw th3;
                                        } catch (Throwable th4) {
                                            th3.addSuppressed(th4);
                                            throw th3;
                                        }
                                    }
                                }
                                dataOutputStream.writeLong(expiration);
                                dataOutputStream.close();
                            } catch (Throwable th5) {
                                try {
                                    fileOutputStream.close();
                                    throw th5;
                                } catch (Throwable th6) {
                                    th5.addSuppressed(th6);
                                    throw th5;
                                }
                            }
                        }
                        if (bitmapDecodeStream != null) {
                            bitmapDecodeFile = bitmapDecodeStream;
                        }
                        if (httpURLConnection2 != null) {
                            httpURLConnection2.disconnect();
                        }
                        return bitmapDecodeFile;
                    } catch (Throwable th7) {
                        if (inputStream == null) {
                            throw th7;
                        }
                        try {
                            inputStream.close();
                            throw th7;
                        } catch (Throwable th8) {
                            th7.addSuppressed(th8);
                            throw th7;
                        }
                    }
                } catch (Exception unused3) {
                    httpURLConnection = httpURLConnection2;
                    if (httpURLConnection != null) {
                        httpURLConnection.disconnect();
                    }
                    return bitmapDecodeFile;
                } catch (Throwable th9) {

                    httpURLConnection = httpURLConnection2;
                    if (httpURLConnection != null) {
                        httpURLConnection.disconnect();
                    }
                    throw th9;
                }
            } catch (Exception unused4) {
            } catch (Throwable th10) {
                throw th10;
            }
        }
        return bitmapDecodeFile;
    }

    @Override // android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        this.pool.shutdownNow();
        this.tiles.evictAll();
    }
}
