package com.liuzhihang.doc.view.utils;

import com.intellij.notification.BrowseNotificationAction;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroup;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationListener;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.liuzhihang.doc.view.DocViewBundle;
import icons.DocViewIcons;
import org.apache.commons.lang3.ArrayUtils;
import org.jetbrains.annotations.NotNull;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;

/**
 * 进行消息通知工具类
 * <p>
 * https://plugins.jetbrains.com/docs/intellij/notifications.html?from=jetbrains.org
 *
 * @author liuzhihang
 * @date 2020/2/28 18:52
 */
public final class NotificationUtil {

    private NotificationUtil() {}

    private static final String NOTIFICATION_GROUP_ID = "doc-view.NotificationGroup";

    private static NotificationGroup notificationGroup() {
        return NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP_ID);
    }

    /**
     * 通知
     *
     * @param title 标题
     * @param content 内容
     * @param actions 动作
     */
    public static void notify(String title, String content, AnAction... actions) {
        Notification notification = notificationGroup().createNotification(
            title, content,
            NotificationType.INFORMATION, NotificationListener.URL_OPENING_LISTENER);

        if (ArrayUtils.isNotEmpty(actions)) {
            for (AnAction action : actions) {
                notification.addAction(action);
            }
        }

        notification.notify(null);
    }

    public static void notifyWarn(Project project, String message) {

        notificationGroup().createNotification(message, NotificationType.WARNING).notify(project);
    }

    public static void notifyInfo(Project project, String message) {

        notificationGroup().createNotification(message, NotificationType.INFORMATION).notify(project);
    }

    public static void notifyError(Project project, String message) {

        notificationGroup().createNotification(message, NotificationType.ERROR).notify(project);
    }

    /**
     * @param project
     * @param docPlatform 接口平台名称
     * @param link        打开地址
     */
    public static void uploadSuccess(Project project, String docPlatform, String link) {
        uploadSuccess(project, docPlatform, link, null);
    }

    public static void uploadSuccess(Project project, String docPlatform, String link, String warning) {
        boolean categoryFallback = "YApi".equals(docPlatform) && link != null
                && link.matches(".*/interface/api/cat_[0-9]+/?");
        if (categoryFallback && (warning == null || warning.isBlank())) {
            warning = DocViewBundle.message("notify.upload.detail.unresolved");
        }
        boolean hasWarning = warning != null && !warning.isBlank();
        String info = DocViewBundle.message("notify.upload.success.info", docPlatform);
        if (hasWarning) {
            info += "<br/>" + warning;
        }
        String linkText = DocViewBundle.message(categoryFallback
                ? "notify.upload.category.link.text" : "notify.upload.success.link.text");
        String copy = DocViewBundle.message("notify.upload.success.link.copy");

        Notification notification = notificationGroup()
                .createNotification(DocViewBundle.message("title"), info, hasWarning ? NotificationType.WARNING : NotificationType.INFORMATION)
                .setIcon(DocViewIcons.DOC_VIEW);
        if (link != null && !link.isBlank()) {
            notification.addAction(new BrowseNotificationAction(linkText, link))
                .addAction(new NotificationAction(copy) {
                    @Override
                    public void actionPerformed(@NotNull AnActionEvent e, @NotNull Notification notification) {
                        notification.expire();
                        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                        StringSelection selection = new StringSelection(link);
                        clipboard.setContents(selection, selection);
                    }
                });
        }
        notification.notify(project);
    }

}
