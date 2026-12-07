package com.liuzhihang.doc.view.integration.intellij.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import com.liuzhihang.doc.view.config.YApiSettings;
import com.liuzhihang.doc.view.config.YApiProfiles;
import com.liuzhihang.doc.view.exception.McpException;
import com.liuzhihang.doc.view.exception.YApiRemoteException;
import com.liuzhihang.doc.view.integration.impl.YApiFacadeServiceImpl;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Read documentation using the credentials of the project that owns it. */
final class YApiDocumentLookup {
    private static final Pattern DETAIL = Pattern.compile("(.*/)?project/([1-9][0-9]*)/interface/api/([1-9][0-9]*)/?");

    private YApiDocumentLookup() { }

    static JsonObject get(String url) throws Exception {
        URI link = httpUrl(url);
        Matcher match = DETAIL.matcher(link.getRawPath());
        if (!match.matches()) {
            throw invalid("请输入包含项目 ID 和接口 ID 的 YApi 详情链接");
        }
        long projectId;
        long interfaceId;
        try {
            projectId = Long.parseLong(match.group(2));
            interfaceId = Long.parseLong(match.group(3));
        } catch (NumberFormatException ignored) {
            throw invalid("YApi 项目或接口 ID 超出范围");
        }
        YApiRemoteException lastFailure = null;
        for (YApiSettings settings : candidates(null)) {
            if (settings.getProjectId() != projectId) {
                continue;
            }
            URI base = YApiProfiles.baseUri(settings.getUrl());
            if (matchesSite(base, link, match.group(1))) {
                try {
                    JsonObject result = facade().getInterface(base.toString(), projectId, settings.getToken(), interfaceId);
                    result.addProperty("yapiUrl", detailUrl(base, projectId, interfaceId));
                    return result;
                } catch (YApiRemoteException failure) {
                    lastFailure = failure;
                }
            }
        }
        if (lastFailure != null) {
            throw lastFailure;
        }
        throw new McpException(McpException.Code.YAPI_NOT_CONFIGURED,
                "缺少此 YApi 站点和项目 " + projectId + " 的访问配置");
    }

    static JsonObject find(Project project, String url, String method) throws Exception {
        String path = businessPath(url);
        YApiSettings current = YApiProfiles.effective(project);
        List<YApiSettings> candidates = candidates(current);
        if (candidates.isEmpty()) {
            throw new McpException(McpException.Code.YAPI_NOT_CONFIGURED, "请配置当前工程的 YApi 或添加共享 Token");
        }
        Map<String, JsonObject> matches = new LinkedHashMap<>();
        Map<Target, JsonObject> failures = new LinkedHashMap<>();
        Set<Target> searched = new HashSet<>();
        String filter = method == null || method.isBlank() ? null : method.trim();
        for (YApiSettings settings : candidates) {
            URI base = YApiProfiles.baseUri(settings.getUrl());
            long projectId = settings.getProjectId();
            Target target = new Target(base, projectId);
            if (searched.contains(target)) {
                continue;
            }
            try {
                for (var item : facade().findInterfaces(base.toString(), projectId, settings.getToken(), path, filter)) {
                    JsonObject row = new JsonObject();
                    row.addProperty("id", item.getId());
                    row.addProperty("projectId", projectId);
                    row.addProperty("title", item.getTitle());
                    row.addProperty("method", item.getMethod());
                    row.addProperty("path", item.getPath());
                    String link = detailUrl(base, projectId, item.getId());
                    row.addProperty("yapiUrl", link);
                    matches.put(link, row);
                }
                searched.add(target);
                failures.remove(target);
                if (settings == current && !matches.isEmpty()) {
                    break;
                }
            } catch (YApiRemoteException failure) {
                JsonObject error = new JsonObject();
                error.addProperty("site", base.toString());
                error.addProperty("projectId", projectId);
                error.addProperty("message", failure.getMessage());
                failures.put(target, error);
            }
        }
        JsonArray rows = new JsonArray();
        matches.values().forEach(rows::add);
        JsonObject result = new JsonObject();
        result.add("matches", rows);
        result.addProperty("complete", failures.isEmpty());
        if (failures.isEmpty() || !matches.isEmpty()) {
            result.addProperty("found", !matches.isEmpty());
        }
        if (!failures.isEmpty()) {
            JsonArray errors = new JsonArray();
            failures.values().forEach(errors::add);
            result.add("failures", errors);
            if (matches.isEmpty()) {
                result.addProperty("errorCode", "YAPI_SEARCH_INCOMPLETE");
            }
        }
        return result;
    }

    // Prefer the selected credential, then shared profiles, then older per-project settings.
    private static List<YApiSettings> candidates(YApiSettings current) {
        List<YApiSettings> settings = new ArrayList<>();
        if (current != null) {
            settings.add(current);
        }
        for (var entry : YApiProfiles.getInstance().snapshot()) {
            settings.add(entry.asSettings());
        }
        for (Project open : ProjectManager.getInstance().getOpenProjects()) {
            if (!open.isDisposed()) {
                var local = YApiSettings.getInstance(open).snapshot();
                if (local.getProfileId() == null) {
                    settings.add(local);
                }
            }
        }
        Map<Target, Set<String>> seen = new LinkedHashMap<>();
        List<YApiSettings> ordered = new ArrayList<>();
        for (YApiSettings setting : settings) {
            if (setting.getToken() == null || setting.getToken().isBlank()
                    || setting.getProjectId() == null || setting.getProjectId() <= 0) {
                continue;
            }
            URI base;
            try {
                base = YApiProfiles.baseUri(setting.getUrl());
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            Set<String> tokens = seen.computeIfAbsent(new Target(base, setting.getProjectId()), unused -> new HashSet<>());
            if (tokens.add(setting.getToken())) {
                ordered.add(setting);
            }
        }
        return ordered;
    }

    private record Target(URI base, long projectId) {}

    static String businessPath(String value) {
        if (value == null || value.isBlank()) {
            throw invalid("请输入业务接口路径或完整 HTTP URL");
        }
        String path = value.trim().split("[?#]", 2)[0];
        if (path.startsWith("//")) {
            throw invalid("完整 URL 需要 http 或 https 协议");
        }
        if (path.startsWith("/")) {
            return path;
        }
        String raw = httpUrl(path).getRawPath();
        return raw.isEmpty() ? "/" : raw;
    }

    private static String detailUrl(URI base, long projectId, long id) {
        return base + "/project/" + projectId + "/interface/api/" + id;
    }

    static boolean matchesSite(URI base, URI link, String prefix) {
        return base.getScheme().equalsIgnoreCase(link.getScheme())
                && base.getHost().equalsIgnoreCase(link.getHost())
                && effectivePort(base) == effectivePort(link)
                && (base.getRawPath() + "/").equals(prefix);
    }

    private static int effectivePort(URI uri) {
        return uri.getPort() >= 0 ? uri.getPort() : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
    }

    private static URI httpUrl(String value) {
        if (value != null) {
            try {
                URI uri = URI.create(value.trim());
                if (uri.getHost() != null && uri.getRawUserInfo() == null &&
                        ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                    return uri;
                }
            } catch (IllegalArgumentException ignored) {
                // Never include user-provided query strings in error messages.
            }
        }
        throw invalid("请输入有效的 HTTP 或 HTTPS URL");
    }

    private static McpException invalid(String message) {
        return new McpException(McpException.Code.INVALID_ARGUMENT, message);
    }

    private static YApiFacadeServiceImpl facade() {
        return ApplicationManager.getApplication().getService(YApiFacadeServiceImpl.class);
    }
}
