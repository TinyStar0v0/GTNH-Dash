package com.gtnhdash.data;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import com.gtnhdash.web.Json;

/** Per-machine group and note, stored server side so every browser sees the same layout. */
public final class MachineMeta {

    private final File file;
    private final Properties props = new Properties();

    public MachineMeta(File dir) {
        this.file = new File(dir, "gtnhdash-machines.properties");
        FileInputStream in = null;
        try {
            if (file.isFile()) {
                in = new FileInputStream(file);
                props.load(in);
            }
        } catch (Exception ignored) {
        } finally {
            close(in);
        }
    }

    public synchronized void set(String id, String group, String note) {
        if (id == null || id.isEmpty()) return;
        if (group == null) group = "";
        if (note == null) note = "";
        group = group.trim();
        note = note.trim();
        if (group.length() > 40) group = group.substring(0, 40);
        if (note.length() > 200) note = note.substring(0, 200);
        props.setProperty("g." + id, group);
        props.setProperty("n." + id, note);
        save();
    }

    public synchronized Json.Obj json() {
        Json.Obj meta = Json.obj();
        List<String> groups = new ArrayList<String>();
        for (String key : props.stringPropertyNames()) {
            if (!key.startsWith("g.")) continue;
            String id = key.substring(2);
            String group = props.getProperty(key, "");
            String note = props.getProperty("n." + id, "");
            if (group.isEmpty() && note.isEmpty()) continue;
            Json.Obj entry = Json.obj();
            entry.put("group", group);
            entry.put("note", note);
            meta.put(id, entry);
            if (!group.isEmpty() && !groups.contains(group)) groups.add(group);
        }
        Collections.sort(groups);
        Json.Arr names = Json.arr();
        for (String g : groups) names.add(g);
        Json.Obj root = Json.obj();
        root.put("groups", names);
        root.put("meta", meta);
        return root;
    }

    private void save() {
        FileOutputStream out = null;
        try {
            if (!file.getParentFile().isDirectory()) file.getParentFile()
                .mkdirs();
            out = new FileOutputStream(file);
            props.store(out, "GTNH Dash machine groups/notes");
        } catch (IOException ignored) {
        } finally {
            close(out);
        }
    }

    private static void close(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (IOException ignored) {}
    }
}
