package at.mlautner.morlidrive;

/* JADX INFO: loaded from: classes.dex */
final class CockpitActions {
    static final String[] DEFAULT = {"Navi", "Radar", "Gefahr", "Tanken", "Parken", "Fahrten", "Fahrzeug"};
    private final Store db;

    CockpitActions(Store store) {
        this.db = store;
    }

    java.util.List<String> visible() {
        java.util.ArrayList arrayList = new java.util.ArrayList();
        Store store = this.db;
        String[] strArr = DEFAULT;
        String str = store.get("cockpit_actions", String.join(",", strArr));
        java.util.List listAsList = java.util.Arrays.asList(strArr);
        for (String str2 : str.split(",")) {
            if (listAsList.contains(str2) && !arrayList.contains(str2)) {
                arrayList.add(str2);
            }
        }
        return arrayList;
    }

    void save(java.util.List<String> list) {
        this.db.set("cockpit_actions", String.join(",", list));
    }
}

