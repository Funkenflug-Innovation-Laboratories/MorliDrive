package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class MarkerSync {
    private static final int MAX_BYTES = 2000000;

    MarkerSync() {
    }

    static int synchronize(Store store, String str, String str2) throws Exception {
        for (int i = 0; i < 3; i++) {
            MarkerSync.Remote remoteFetch = fetch(str, str2);
            java.util.TreeMap<String, org.json.JSONObject> treeMap = new java.util.TreeMap<>();
            merge(treeMap, remoteFetch.marks);
            merge(treeMap, store.sharedMarks());
            org.json.JSONArray jSONArray = new org.json.JSONArray();
            int i2 = 0;
            for (org.json.JSONObject jSONObject : treeMap.values()) {
                jSONArray.put(jSONObject);
                if (jSONObject.getInt("deleted") == 0) {
                    i2++;
                }
            }
            if (remoteFetch.tag != null && jSONArray.toString().equals(remoteFetch.marks.toString())) {
                store.mergeSharedMarks(jSONArray);
                return i2;
            }
            if (publish(str, str2, remoteFetch.tag, jSONArray)) {
                store.mergeSharedMarks(jSONArray);
                return i2;
            }
        }
        throw new java.io.IOException("Die Datei wurde parallel geändert. Bitte nochmals synchronisieren.");
    }

    private static void merge(java.util.TreeMap<String, org.json.JSONObject> treeMap, org.json.JSONArray jSONArray) throws Exception {
        java.util.TreeMap<String, org.json.JSONObject> treeMap2;
        int i = 0;
        while (i < jSONArray.length()) {
            org.json.JSONObject jSONObject = jSONArray.getJSONObject(i);
            String string = jSONObject.getString("uuid");
            String string2 = jSONObject.getString("kind");
            double d = jSONObject.getDouble("lat");
            double d2 = jSONObject.getDouble("lon");
            int i2 = i;
            long j = jSONObject.getLong("changed");
            long j2 = jSONObject.getLong("time");
            int i3 = jSONObject.getInt("deleted");
            if (!string.matches("[0-9a-f]{32}") || ((!"Radar".equals(string2) && !"Gefahr".equals(string2)) || !Double.isFinite(d) || Math.abs(d) > 90.0d || !Double.isFinite(d2) || Math.abs(d2) > 180.0d || j < 0 || j2 < 0 || (i3 != 0 && i3 != 1))) {
                throw new java.io.IOException("Ungültige Radar- oder Gefahrenmarkierung.");
            }
            org.json.JSONObject jSONObject2 = treeMap.get(string);
            if (jSONObject2 == null || j > jSONObject2.getLong("changed") || (j == jSONObject2.getLong("changed") && i3 > jSONObject2.getInt("deleted"))) {
                org.json.JSONObject jSONObjectPut = new org.json.JSONObject().put("uuid", string).put("time", j2).put("lat", d).put("lon", d2).put("kind", string2).put("changed", j).put("deleted", i3);
                treeMap2 = treeMap;
                treeMap2.put(string, jSONObjectPut);
            } else {
                treeMap2 = treeMap;
            }
            i = i2 + 1;
        }
    }

    private static MarkerSync.Remote fetch(String str, String str2) throws Exception {
        javax.net.ssl.HttpsURLConnection httpsURLConnectionConnect = connect(str, str2);
        try {
            int responseCode = httpsURLConnectionConnect.getResponseCode();
            if (responseCode == 404) {
                MarkerSync.Remote remote = new MarkerSync.Remote(null, new org.json.JSONArray());
                httpsURLConnectionConnect.disconnect();
                return remote;
            }
            if (responseCode != 200) {
                throw new java.io.IOException("WebDAV: HTTP " + responseCode);
            }
            String headerField = httpsURLConnectionConnect.getHeaderField("ETag");
            if (headerField == null || headerField.length() < 2 || headerField.charAt(0) != '\"' || headerField.charAt(headerField.length() - 1) != '\"') {
                throw new java.io.IOException("Der Server liefert keine verwendbare Dateiversion (ETag).");
            }
            java.io.InputStream inputStream = httpsURLConnectionConnect.getInputStream();
            try {
                java.io.ByteArrayOutputStream byteArrayOutputStream = new java.io.ByteArrayOutputStream();
                try {
                    byte[] bArr = new byte[8192];
                    while (true) {
                        int i = inputStream.read(bArr);
                        if (i != -1) {
                            if (byteArrayOutputStream.size() + i > MAX_BYTES) {
                                throw new java.io.IOException("Markierungsdatei ist zu groß.");
                            }
                            byteArrayOutputStream.write(bArr, 0, i);
                        } else {
                            org.json.JSONObject jSONObject = new org.json.JSONObject(byteArrayOutputStream.toString("UTF-8"));
                            if (jSONObject.optInt("version") != 1) {
                                throw new java.io.IOException("Die WebDAV-Datei ist keine gültige Markierungsliste für Spurfalke.");
                            }
                            MarkerSync.Remote remote2 = new MarkerSync.Remote(headerField, jSONObject.getJSONArray("marks"));
                            byteArrayOutputStream.close();
                            if (inputStream != null) {
                                inputStream.close();
                            }
                            httpsURLConnectionConnect.disconnect();
                            return remote2;
                        }
                    }
                } catch (Throwable th) {
                    try {
                        byteArrayOutputStream.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                    throw th;
                }
            } catch (Throwable th3) {
                if (inputStream != null) {
                    try {
                        inputStream.close();
                    } catch (Throwable th4) {
                        th3.addSuppressed(th4);
                    }
                }
                throw th3;
            }
        } catch (Throwable th5) {
            httpsURLConnectionConnect.disconnect();
            throw th5;
        }
    }

    private static boolean publish(String str, String str2, String str3, org.json.JSONArray jSONArray) throws Exception {
        byte[] bytes = new org.json.JSONObject().put("version", 1).put("marks", jSONArray).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) {
            throw new java.io.IOException("Markierungsdatei ist zu groß.");
        }
        javax.net.ssl.HttpsURLConnection httpsURLConnectionConnect = connect(str, str2);
        try {
            httpsURLConnectionConnect.setRequestMethod("PUT");
            httpsURLConnectionConnect.setDoOutput(true);
            httpsURLConnectionConnect.setRequestProperty("Content-Type", "application/json");
            if (str3 == null) {
                httpsURLConnectionConnect.setRequestProperty("If-None-Match", "*");
            } else {
                httpsURLConnectionConnect.setRequestProperty("If-Match", str3);
            }
            httpsURLConnectionConnect.setFixedLengthStreamingMode(bytes.length);
            java.io.OutputStream outputStream = httpsURLConnectionConnect.getOutputStream();
            try {
                outputStream.write(bytes);
                if (outputStream != null) {
                    outputStream.close();
                }
                int responseCode = httpsURLConnectionConnect.getResponseCode();
                if (responseCode == 412) {
                    httpsURLConnectionConnect.disconnect();
                    return false;
                }
                if (responseCode != 200 && responseCode != 201 && responseCode != 204) {
                    throw new java.io.IOException("WebDAV-Schreibzugriff: HTTP " + responseCode);
                }
                httpsURLConnectionConnect.disconnect();
                return true;
            } catch (Throwable th) {
                if (outputStream != null) {
                    try {
                        outputStream.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (Throwable th3) {
            httpsURLConnectionConnect.disconnect();
            throw th3;
        }
    }

    private static javax.net.ssl.HttpsURLConnection connect(String str, String str2) throws Exception {
        javax.net.ssl.HttpsURLConnection httpsURLConnection = (javax.net.ssl.HttpsURLConnection) new java.net.URL(HomeLabApi.base(str)).openConnection();
        httpsURLConnection.setInstanceFollowRedirects(false);
        httpsURLConnection.setUseCaches(false);
        httpsURLConnection.setConnectTimeout(8000);
        httpsURLConnection.setReadTimeout(12000);
        httpsURLConnection.setRequestProperty("Accept", "application/json");
        if (!str2.isEmpty()) {
            httpsURLConnection.setRequestProperty("Authorization", "Basic " + android.util.Base64.encodeToString(str2.getBytes(java.nio.charset.StandardCharsets.UTF_8), 2));
        }
        return httpsURLConnection;
    }

    private static final class Remote {
        final org.json.JSONArray marks;
        final String tag;

        Remote(String str, org.json.JSONArray jSONArray) {
            this.tag = str;
            this.marks = jSONArray;
        }
    }
}
