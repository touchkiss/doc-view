package com.liuzhihang.doc.view.ui.settings.comment;

import com.intellij.openapi.options.ConfigurationException;
import com.intellij.util.ui.FormBuilder;
import com.liuzhihang.doc.view.config.EasyDocConfig;

import javax.swing.JComboBox;
import javax.swing.JTextField;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Shared draft fields; each language supplies only its own persisted properties. */
public final class CommentSettingsEditor {
    private final FormBuilder form;
    private final List<Field<?>> fields = new ArrayList<>();
    private final JTextField date = new JTextField(22);

    CommentSettingsEditor(FormBuilder form) {
        this.form = form;
    }

    public void author(Function<EasyDocConfig, String> read, BiConsumer<EasyDocConfig, String> write) {
        JTextField author = new JTextField(22);
        form.addLabeledComponent("作者", author);
        fields.add(new Field<>("作者", read, write, author::getText, author::setText));
    }

    public void dateFormat(Function<EasyDocConfig, String> read, BiConsumer<EasyDocConfig, String> write) {
        form.addLabeledComponent("日期格式", date);
        fields.add(new Field<>("日期格式", read, write, date::getText, date::setText));
    }

    public void fieldStyle(Function<EasyDocConfig, Boolean> read, BiConsumer<EasyDocConfig, Boolean> write) {
        choices("属性注释形式", read, write, List.of(true, false), List.of("单行模式", "普通模式"));
    }

    public <T> void choices(String label, Function<EasyDocConfig, T> read, BiConsumer<EasyDocConfig, T> write,
                            List<T> values, List<String> labels) {
        JComboBox<String> box = new JComboBox<>(labels.toArray(String[]::new));
        form.addLabeledComponent(label, box);
        fields.add(new Field<>(label, read, write,
                () -> box.getSelectedIndex() < 0 ? null : values.get(box.getSelectedIndex()),
                value -> box.setSelectedIndex(value == null ? -1 : values.indexOf(value))));
    }

    void reset(EasyDocConfig settings) {
        fields.forEach(field -> field.reset(settings));
    }

    boolean isModified(EasyDocConfig settings) {
        return fields.stream().anyMatch(field -> field.isModified(settings));
    }

    void apply(EasyDocConfig settings) throws ConfigurationException {
        for (Field<?> field : fields) {
            if (field.draft.get() == null) {
                throw new ConfigurationException("请选择" + field.label);
            }
        }
        try {
            LocalDateTime.now().format(DateTimeFormatter.ofPattern(date.getText()));
        } catch (IllegalArgumentException | DateTimeException e) {
            throw new ConfigurationException("日期格式无法用于生成注释：" + date.getText());
        }
        fields.forEach(field -> field.save(settings));
    }

    private record Field<T>(String label, Function<EasyDocConfig, T> read, BiConsumer<EasyDocConfig, T> write,
                            Supplier<T> draft, Consumer<T> display) {
        void reset(EasyDocConfig settings) {
            display.accept(read.apply(settings));
        }

        boolean isModified(EasyDocConfig settings) {
            return !Objects.equals(read.apply(settings), draft.get());
        }

        void save(EasyDocConfig settings) {
            write.accept(settings, draft.get());
        }
    }
}
