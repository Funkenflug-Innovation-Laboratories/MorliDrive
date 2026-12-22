package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class OfflineTiles {
    OfflineTiles() {
    }

    static java.io.File file(android.content.Context context) {
        return new java.io.File(context.getFilesDir(), "offline-map.mbtiles");
    }

    /* JADX WARN: Code duplicated, block: B:61:0x00bd A[EXC_TOP_SPLITTER, SYNTHETIC] */
    static void importFile(android.content.Context context, android.net.Uri uri) throws java.io.IOException {
        java.io.File file = file(context);
        java.io.File fileCreateTempFile = java.io.File.createTempFile("offline-map-", ".tmp", context.getFilesDir());
        try {
            java.io.InputStream inputStreamOpenInputStream = context.getContentResolver().openInputStream(uri);
            try {
                if (inputStreamOpenInputStream == null) {
                    throw new java.io.IOException("Datei nicht lesbar");
                }
                java.nio.file.Files.copy(inputStreamOpenInputStream, fileCreateTempFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if (inputStreamOpenInputStream != null) {
                    inputStreamOpenInputStream.close();
                }
                android.database.sqlite.SQLiteDatabase sQLiteDatabaseOpen = open(fileCreateTempFile);
                try {
                    String lowerCase = metadata(sQLiteDatabaseOpen, "format").toLowerCase(java.util.Locale.ROOT);
                    if (!lowerCase.equals("png") && !lowerCase.equals("jpg") && !lowerCase.equals("jpeg") && !lowerCase.equals("webp")) {
                        throw new java.io.IOException("Raster-MBTiles mit PNG, JPEG oder WebP benötigt");
                    }
                    android.database.Cursor cursorRawQuery = sQLiteDatabaseOpen.rawQuery("SELECT tile_data FROM tiles LIMIT 1", null);
                    try {
                        if (!cursorRawQuery.moveToFirst() || decode(cursorRawQuery.getBlob(0)) == null) {
                            throw new java.io.IOException("Keine lesbaren Bildkacheln gefunden");
                        }
                        if (cursorRawQuery != null) {
                            cursorRawQuery.close();
                        }
                        if (sQLiteDatabaseOpen != null) {
                            sQLiteDatabaseOpen.close();
                        }
                        java.nio.file.Files.move(fileCreateTempFile.toPath(), file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        java.nio.file.Files.deleteIfExists(fileCreateTempFile.toPath());
                        return;
                    } catch (Throwable th) {
                        if (cursorRawQuery != null) {
                            try {
                                cursorRawQuery.close();
                            } catch (Throwable th2) {
                                th.addSuppressed(th2);
                            }
                        }
                        throw th;
                    }
                } catch (Throwable th3) {
                    if (sQLiteDatabaseOpen != null) {
                        try {
                            sQLiteDatabaseOpen.close();
                        } catch (Throwable th4) {
                            th3.addSuppressed(th4);
                        }
                    }
                    throw th3;
                }
            } catch (Throwable th5) {
                if (inputStreamOpenInputStream != null) {
                    try {
                        inputStreamOpenInputStream.close();
                    } catch (Throwable th6) {
                        th5.addSuppressed(th6);
                    }
                }
                throw th5;
            }
        } catch (Throwable th7) {
            java.nio.file.Files.deleteIfExists(fileCreateTempFile.toPath());
            throw th7;
        }
    }

    private static android.database.sqlite.SQLiteDatabase open(java.io.File file) {
        return android.database.sqlite.SQLiteDatabase.openDatabase(file.getPath(), null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY | android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }

    private static String metadata(android.database.sqlite.SQLiteDatabase sQLiteDatabase, String str) {
        android.database.Cursor cursorRawQuery = sQLiteDatabase.rawQuery("SELECT value FROM metadata WHERE name=? LIMIT 1", new String[]{str});
        try {
            String string = cursorRawQuery.moveToFirst() ? cursorRawQuery.getString(0) : "";
            if (cursorRawQuery != null) {
                cursorRawQuery.close();
            }
            return string;
        } catch (Throwable th) {
            if (cursorRawQuery != null) {
                try {
                    cursorRawQuery.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
    }

    static int initialZoom(java.io.File file, boolean z) {
        int iMin = z ? 16 : 7;
        if (!file.isFile()) {
            return iMin;
        }
        try {
            android.database.sqlite.SQLiteDatabase sQLiteDatabaseOpen = open(file);
            if (!z) {
                try {
                    String[] strArrSplit = metadata(sQLiteDatabaseOpen, "center").split(",");
                    if (strArrSplit.length == 3) {
                        iMin = Integer.parseInt(strArrSplit[2]);
                    }
                } catch (Throwable th) {
                    if (sQLiteDatabaseOpen != null) {
                        try {
                            sQLiteDatabaseOpen.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                    }
                    throw th;
                }
            }
            String strMetadata = metadata(sQLiteDatabaseOpen, "minzoom");
            String strMetadata2 = metadata(sQLiteDatabaseOpen, "maxzoom");
            if (!strMetadata.isEmpty()) {
                iMin = Math.max(iMin, Integer.parseInt(strMetadata));
            }
            if (!strMetadata2.isEmpty()) {
                iMin = Math.min(iMin, Integer.parseInt(strMetadata2));
            }
            int iMax = Math.max(0, Math.min(20, iMin));
            if (sQLiteDatabaseOpen != null) {
                sQLiteDatabaseOpen.close();
            }
            return iMax;
        } catch (RuntimeException unused) {
            return iMin;
        }
    }

    static double[] center(java.io.File file) {
        if (file.isFile()) {
            try {
                android.database.sqlite.SQLiteDatabase sQLiteDatabaseOpen = open(file);
                try {
                    String[] strArrSplit = metadata(sQLiteDatabaseOpen, "center").split(",");
                    if (strArrSplit.length >= 2) {
                        double d = Double.parseDouble(strArrSplit[1]);
                        double d2 = Double.parseDouble(strArrSplit[0]);
                        if (Math.abs(d) <= 85.0d && Math.abs(d2) <= 180.0d) {
                            double[] dArr = {d, d2};
                            if (sQLiteDatabaseOpen != null) {
                                sQLiteDatabaseOpen.close();
                            }
                            return dArr;
                        }
                    }
                    if (sQLiteDatabaseOpen != null) {
                        sQLiteDatabaseOpen.close();
                    }
                } catch (Throwable th) {
                    if (sQLiteDatabaseOpen != null) {
                        try {
                            sQLiteDatabaseOpen.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                    }
                    throw th;
                }
            } catch (RuntimeException unused) {
            }
        }
        return new double[]{47.64d, 14.3d};
    }

    static String attribution(java.io.File file) {
        if (!file.isFile()) {
            return "";
        }
        try {
            android.database.sqlite.SQLiteDatabase sQLiteDatabaseOpen = open(file);
            try {
                String strTrim = android.text.Html.fromHtml(metadata(sQLiteDatabaseOpen, "attribution"), 63).toString().trim();
                if (strTrim.isEmpty()) {
                    strTrim = "Offlinekarte";
                }
                if (sQLiteDatabaseOpen != null) {
                    sQLiteDatabaseOpen.close();
                }
                return strTrim;
            } catch (Throwable th) {
                if (sQLiteDatabaseOpen != null) {
                    try {
                        sQLiteDatabaseOpen.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (RuntimeException unused) {
            return "Offlinekarte";
        }
    }

    static android.graphics.Bitmap tile(java.io.File file, int i, int i2, int i3) {
        if (!file.isFile()) {
            return null;
        }
        try {
            android.database.sqlite.SQLiteDatabase sQLiteDatabaseOpen = open(file);
            try {
                android.database.Cursor cursorRawQuery = sQLiteDatabaseOpen.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1", new String[]{Integer.toString(i), Integer.toString(i2), Integer.toString(((1 << i) - 1) - i3)});
                try {
                    android.graphics.Bitmap bitmapDecode = cursorRawQuery.moveToFirst() ? decode(cursorRawQuery.getBlob(0)) : null;
                    if (cursorRawQuery != null) {
                        cursorRawQuery.close();
                    }
                    if (sQLiteDatabaseOpen != null) {
                        sQLiteDatabaseOpen.close();
                    }
                    return bitmapDecode;
                } catch (Throwable th) {
                    if (cursorRawQuery != null) {
                        try {
                            cursorRawQuery.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                    }
                    throw th;
                }
            } catch (Throwable th3) {
                if (sQLiteDatabaseOpen != null) {
                    try {
                        sQLiteDatabaseOpen.close();
                    } catch (Throwable th4) {
                        th3.addSuppressed(th4);
                    }
                }
                throw th3;
            }
        } catch (RuntimeException unused) {
            return null;
        }
    }

    private static android.graphics.Bitmap decode(byte[] bArr) {
        android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(bArr, 0, bArr.length, options);
        if (options.outWidth < 1 || options.outHeight < 1 || options.outWidth > 1024 || options.outHeight > 1024) {
            return null;
        }
        return android.graphics.BitmapFactory.decodeByteArray(bArr, 0, bArr.length);
    }
}

