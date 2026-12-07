package com.liuzhihang.doc.view.config;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.RoamingType;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.project.Project;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** Shared credentials. Project state stores only the selected entry ID when a shared entry is used. */
@State(name = "DocViewYApiProfiles", storages = @Storage(value = "DocViewYApiProfiles.xml", roamingType = RoamingType.DISABLED))
public final class YApiProfiles implements PersistentStateComponent<YApiProfiles.Stored> {
    public static final class Stored {
        public List<Entry> entries = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class Entry {
        private String id;
        private String name;
        private String url;
        private long projectId;
        private String token;

        @Override
        public String toString() {
            return (name == null || name.isBlank() ? "" : name + " · ") + url + " / " + projectId;
        }

        Entry copy() {
            return new Entry(id, name, url, projectId, token);
        }

        public YApiSettings asSettings() {
            YApiSettings value = new YApiSettings();
            value.setUrl(url);
            value.setProjectId(projectId);
            value.setToken(token);
            return value;
        }
    }

    private List<Entry> entries = List.of();

    public static YApiProfiles getInstance() {
        return ApplicationManager.getApplication().getService(YApiProfiles.class);
    }

    public synchronized List<Entry> snapshot() {
        return entries.stream().map(Entry::copy).toList();
    }

    public synchronized boolean replace(List<Entry> expected, List<Entry> values) {
        if (!entries.equals(expected)) {
            return false;
        }
        entries = values.stream().map(Entry::copy).toList();
        return true;
    }

    @Override
    public synchronized Stored getState() {
        Stored stored = new Stored();
        stored.entries = new ArrayList<>(snapshot());
        return stored;
    }

    @Override
    public synchronized void loadState(@NotNull Stored value) {
        entries = value.entries.stream().map(Entry::copy).toList();
    }

    public static YApiSettings effective(Project project) {
        YApiSettings local = YApiSettings.getInstance(project).snapshot();
        String id = local.getProfileId();
        if (id == null || id.isBlank()) {
            return local;
        }
        return getInstance().snapshot().stream().filter(entry -> id.equals(entry.id))
                .findFirst().map(Entry::asSettings).orElseGet(YApiSettings::new);
    }

    public static URI baseUri(String url) {
        if (url != null) {
            try {
                URI uri = URI.create(url.trim().replaceAll("/+$", ""));
                if (uri.getHost() != null && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                        && uri.getRawFragment() == null && uri.getPort() <= 65535
                        && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                    int port = uri.getPort();
                    boolean defaultPort = port == ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
                    return URI.create(uri.getScheme().toLowerCase(java.util.Locale.ROOT) + "://"
                            + uri.getHost().toLowerCase(java.util.Locale.ROOT)
                            + (port < 0 || defaultPort ? "" : ":" + port) + uri.getRawPath());
                }
            } catch (IllegalArgumentException ignored) {
                // Input may contain credentials. Keep it out of exceptions.
            }
        }
        throw new IllegalArgumentException("请输入有效的 YApi 站点地址");
    }
}
