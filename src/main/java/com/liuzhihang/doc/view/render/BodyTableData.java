package com.liuzhihang.doc.view.render;

import com.intellij.openapi.progress.ProgressManager;
import com.liuzhihang.doc.view.dto.DocumentParameterRow;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

/** A display-only projection; parsing, editor and custom-template trees keep their original nodes. */
final class BodyTableData {

    private BodyTableData() {
    }

    static List<DocumentParameterRow> project(List<DocumentParameterRow> rows) {
        return project(rows, "", "", true);
    }

    private static List<DocumentParameterRow> project(List<DocumentParameterRow> rows,
                                                  String sourceParentPrefix,
                                                  String visibleParentPrefix,
                                                  boolean topLevel) {
        List<DocumentParameterRow> visible = new ArrayList<>();
        if (rows == null) {
            return visible;
        }
        for (DocumentParameterRow row : rows) {
            ProgressManager.checkCanceled();
            String sourcePrefix = StringUtils.defaultString(row.getPrefixSymbol2());
            // Container type flags also occur on real fork fields; only explicit synthetic nodes disappear.
            if (row.isSyntheticContainerNode()) {
                visible.addAll(project(row.getChildList(), sourcePrefix, visibleParentPrefix, topLevel));
                continue;
            }
            String levelPrefix = sourcePrefix.startsWith(sourceParentPrefix)
                    ? sourcePrefix.substring(sourceParentPrefix.length()) : sourcePrefix;
            String visiblePrefix = topLevel ? "" : visibleParentPrefix + levelPrefix;

            DocumentParameterRow copy = new DocumentParameterRow();
            copy.setPsiElement(row.getPsiElement());
            copy.setName(row.getName());
            copy.setType(row.getType());
            copy.setRequired(row.getRequired());
            copy.setExample(row.getExample());
            copy.setDescription(row.getDescription());
            copy.setSince(row.getSince());
            copy.setVersion(row.getVersion());
            copy.setTabCount(row.getTabCount());
            copy.setCollection(row.isCollection());
            copy.setMap(row.isMap());
            copy.setSyntheticContainerNode(row.isSyntheticContainerNode());
            copy.setPrefixSymbol1(topLevel ? "" : row.getPrefixSymbol1());
            copy.setPrefixSymbol2(visiblePrefix);
            copy.setChildList(project(row.getChildList(), sourcePrefix, visiblePrefix, false));
            visible.add(copy);
        }
        return visible;
    }
}
