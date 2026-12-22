package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class HomeLabApi {
    HomeLabApi() {
    }

    static String base(String str) throws Exception {
        java.net.URI uri = new java.net.URI(str.trim());
        if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null && uri.getFragment() == null) {
            return uri.toString().replaceAll("/+$", "");
        }
        throw new java.io.IOException("HTTPS-Basisadresse erforderlich");
    }

    static String enc(String str) throws Exception {
        return java.net.URLEncoder.encode(str, "UTF-8");
    }

    static String request(String str, String str2, String str3) throws Exception {
        return request(str,str2,str3,false);
    }

    static String request(String str,String str2,String str3,boolean bearer)throws Exception{
        javax.net.ssl.HttpsURLConnection httpsURLConnection = (javax.net.ssl.HttpsURLConnection) new java.net.URL(str).openConnection();
        try {
            httpsURLConnection.setInstanceFollowRedirects(false);
            httpsURLConnection.setConnectTimeout(10000);
            httpsURLConnection.setReadTimeout(15000);
            httpsURLConnection.setRequestProperty("Accept", "application/json");
            if (str2 != null) {
                httpsURLConnection.setRequestProperty("Authorization", (bearer ? "Bearer " : "Token ") + str2);
            }
            if (str3 != null) {
                httpsURLConnection.setRequestMethod("POST");
                httpsURLConnection.setDoOutput(true);
                httpsURLConnection.setRequestProperty("Content-Type", "application/json");
                java.io.OutputStream outputStream = httpsURLConnection.getOutputStream();
                try {
                    outputStream.write(str3.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    if (outputStream != null) {
                        outputStream.close();
                    }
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
            }
            int responseCode = httpsURLConnection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new java.io.IOException("HTTP " + responseCode);
            }
            java.io.InputStream inputStream = httpsURLConnection.getInputStream();
            try {
                java.io.ByteArrayOutputStream byteArrayOutputStream = new java.io.ByteArrayOutputStream();
                try {
                    byte[] bArr = new byte[4096];
                    while (true) {
                        int i = inputStream.read(bArr);
                        if (i == -1) {
                            String string = byteArrayOutputStream.toString("UTF-8");
                            byteArrayOutputStream.close();
                            if (inputStream != null) {
                                inputStream.close();
                            }
                            httpsURLConnection.disconnect();
                            return string;
                        }
                        if (byteArrayOutputStream.size() + i > 4000000) {
                            throw new java.io.IOException("Antwort zu groß");
                        }
                        byteArrayOutputStream.write(bArr, 0, i);
                    }
                } catch (Throwable th3) {
                    try {
                        byteArrayOutputStream.close();
                    } catch (Throwable th4) {
                        th3.addSuppressed(th4);
                    }
                    throw th3;
                }
            } catch (Throwable th5) {
                if (inputStream != null) {
                    try {
                        inputStream.close();
                    } catch (Throwable th6) {
                        th5.addSuppressed(th6);
                    }
                }
                throw th5;
            }
        } catch (Throwable th7) {
            httpsURLConnection.disconnect();
            throw th7;
        }
    }

    static org.json.JSONArray receipts(String str, String str2, String str3) throws Exception {
        return new org.json.JSONObject(request(base(str) + "/api/documents/?query=" + enc(str3) + "&page_size=20", str2, null)).getJSONArray("results");
    }

    static org.json.JSONObject fuelPage(String url,String key,String query,int page,int tag)throws Exception{
        if(tag<=0)throw new IllegalArgumentException();
        return new org.json.JSONObject(request(base(url)+"/api/documents/?query="+enc(query)
                +"&tags__id__all="+tag+"&fields=id,title,tags,created&ordering=-added&page_size=20&page="+page,key,null));
    }

    static org.json.JSONObject receiptPage(String str, String str2, String str3, int i) throws Exception {
        return new org.json.JSONObject(request(base(str) + "/api/documents/?query=" + enc(str3) + "&ordering=-added&page_size=20&page=" + i, str2, null));
    }

    static org.json.JSONObject receipt(String str, String str2, long j) throws Exception {
        return new org.json.JSONObject(request(base(str) + "/api/documents/" + j + "/", str2, null));
    }

    static String trackerId(String str, String str2) {
        return "md-" + str.substring(0, 12) + "-" + str2.substring(0, 12);
    }

    static org.json.JSONObject ownTracksPoint(String str, org.json.JSONObject jSONObject) throws org.json.JSONException {
        String strTrackerId = trackerId(str, jSONObject.getString("vehicle_tracker"));
        return new org.json.JSONObject().put("_type", "location").put("lat", jSONObject.getDouble("lat")).put("lon", jSONObject.getDouble("lon")).put("tst", jSONObject.getLong("time") / 1000).put("acc", Math.round(jSONObject.getDouble("accuracy"))).put("vel", Math.round(jSONObject.getDouble("kmh"))).put("tid", strTrackerId).put("topic", "owntracks/morlidrive/" + strTrackerId);
    }

    static void sendPoint(String str, String str2, String str3, org.json.JSONObject jSONObject) throws Exception {
        String response=request(base(str) + "/api/v1/owntracks/points",str2,ownTracksPoint(str3,jSONObject).toString(),true);
        // Do not acknowledge an HTML sign-in page returned by a proxy.
        new org.json.JSONArray(response);
    }
}
