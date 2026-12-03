package com.titleforge;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class TitleForgeScreen extends Screen {
    private static final String[] MODES = {"tellraw", "title", "subtitle", "actionbar"};
    private static final String[] MODE_NAMES = {"Chat (/tellraw)", "Screen (Title)", "Subtitle", "Actionbar"};
    private static final String[] COLORS = {
            "white", "gold", "yellow", "green", "dark_green", "aqua", "dark_aqua",
            "blue", "dark_blue", "light_purple", "dark_purple", "red", "dark_red", "gray", "dark_gray"
    };

    private String selectedFolder = "All";
    private String searchQuery = "";
    private int listScroll = 0;
    private boolean showHistory = false;
    private int historyScroll = 0;

    private TextFieldWidget searchField;
    private TextFieldWidget nameField;
    private TextFieldWidget folderField;
    private TextFieldWidget targetField;
    private TextFieldWidget prefixField;
    private TextFieldWidget prefixColorField;
    private TextFieldWidget textColorField;
    private TextFieldWidget fadeInField;
    private TextFieldWidget stayField;
    private TextFieldWidget fadeOutField;
    private TextFieldWidget messageField;

    public TitleForgeScreen() {
        super(Text.literal("TitleForge"));
    }

    private List<Integer> getFilteredIndices() {
        List<Integer> result = new ArrayList<>();
        String q = searchQuery.toLowerCase().trim();
        for (int i = 0; i < ForgeStorage.TEMPLATES.size(); i++) {
            ForgeStorage.MessageTemplate t = ForgeStorage.TEMPLATES.get(i);
            boolean folderOk = selectedFolder.equals("All") || t.folder.equalsIgnoreCase(selectedFolder);
            boolean searchOk = q.isEmpty() || t.name.toLowerCase().contains(q) || t.prefix.toLowerCase().contains(q);
            if (folderOk && searchOk) {
                result.add(i);
            }
        }
        return result;
    }

    private List<String> getAllFolders() {
        Set<String> folders = new LinkedHashSet<>();
        folders.add("All");
        for (ForgeStorage.MessageTemplate t : ForgeStorage.TEMPLATES) {
            if (t.folder != null && !t.folder.trim().isEmpty()) {
                folders.add(t.folder.trim());
            }
        }
        return new ArrayList<>(folders);
    }

    @Override
    protected void init() {
        if (ForgeStorage.TEMPLATES.isEmpty()) {
            ForgeStorage.TEMPLATES.add(new ForgeStorage.MessageTemplate());
            ForgeStorage.selectedIndex = 0;
        }
        if (ForgeStorage.selectedIndex >= ForgeStorage.TEMPLATES.size()) {
            ForgeStorage.selectedIndex = 0;
        }

        ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);

        int margin = 12;
        int leftW = 145;
        int mainX = leftW + margin * 2;
        int mainW = this.width - mainX - margin;

        // Верхняя панель папок
        List<String> folders = getAllFolders();
        int folderX = margin;
        for (String f : folders) {
            int btnW = Math.max(38, this.textRenderer.getWidth(f) + 12);
            if (folderX + btnW > this.width - 95) break;
            boolean active = f.equals(selectedFolder);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(active ? "[" + f + "]" : f), btn -> {
                saveFieldsToTemplate();
                selectedFolder = f;
                listScroll = 0;
                this.clearAndInit();
            }).dimensions(folderX, 8, btnW, 18).build());
            folderX += btnW + 4;
        }

        // Кнопка переключения в Историю
        this.addDrawableChild(ButtonWidget.builder(Text.literal(showHistory ? "◀️ Back" : "History (" + ForgeStorage.HISTORY.size() + ")"), btn -> {
            saveFieldsToTemplate();
            showHistory = !showHistory;
            this.clearAndInit();
        }).dimensions(this.width - 92, 8, 80, 18).build());

        // Поле поиска слева
        this.searchField = new TextFieldWidget(this.textRenderer, margin, 32, leftW, 18, Text.literal("Search"));
        this.searchField.setPlaceholder(Text.literal("Search templates..."));
        this.searchField.setText(searchQuery);
        this.searchField.setChangedListener(text -> {
            searchQuery = text;
            listScroll = 0;
            this.clearAndInit();
        });
        this.addDrawableChild(this.searchField);

        // Список шаблонов слева
        List<Integer> filtered = getFilteredIndices();
        int maxVisible = Math.max(1, (this.height - 115) / 21);
        if (listScroll > Math.max(0, filtered.size() - maxVisible)) {
            listScroll = Math.max(0, filtered.size() - maxVisible);
        }

        for (int i = 0; i < maxVisible && (i + listScroll) < filtered.size(); i++) {
            int realIdx = filtered.get(i + listScroll);
            ForgeStorage.MessageTemplate tpl = ForgeStorage.TEMPLATES.get(realIdx);
            String label = (realIdx == ForgeStorage.selectedIndex ? "▶️ " : "") + tpl.name;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                saveFieldsToTemplate();
                ForgeStorage.selectedIndex = realIdx;
                showHistory = false;
                this.clearAndInit();
            }).dimensions(margin, 55 + i * 21, leftW, 19).build());
        }

        // Кнопки управления списком внизу слева
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+ New"), btn -> {
            saveFieldsToTemplate();
            ForgeStorage.MessageTemplate fresh = new ForgeStorage.MessageTemplate();
            fresh.name = "Template " + (ForgeStorage.TEMPLATES.size() + 1);
            fresh.folder = selectedFolder.equals("All") ? "General" : selectedFolder;
            ForgeStorage.TEMPLATES.add(fresh);
            ForgeStorage.selectedIndex = ForgeStorage.TEMPLATES.size() - 1;
            ForgeStorage.saveTemplates();
            showHistory = false;
            this.clearAndInit();
        }).dimensions(margin, this.height - 50, 70, 19).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Clone"), btn -> {
            saveFieldsToTemplate();
            ForgeStorage.MessageTemplate copy = new ForgeStorage.MessageTemplate();
            copy.name = cur.name + " (Copy)";
            copy.folder = cur.folder;
            copy.mode = cur.mode;
            copy.target = cur.target;
            copy.prefix = cur.prefix;
            copy.prefixColor = cur.prefixColor;
            copy.prefixBold = cur.prefixBold;
            copy.textColor = cur.textColor;
            copy.textBold = cur.textBold;
            copy.textItalic = cur.textItalic;
            copy.fadeIn = cur.fadeIn;
            copy.stay = cur.stay;
            copy.fadeOut = cur.fadeOut;
            ForgeStorage.TEMPLATES.add(copy);
            ForgeStorage.selectedIndex = ForgeStorage.TEMPLATES.size() - 1;
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(margin + 74, this.height - 50, 71, 19).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Delete Template"), btn -> {
            if (ForgeStorage.TEMPLATES.size() > 1) {
                ForgeStorage.TEMPLATES.remove(ForgeStorage.selectedIndex);
                ForgeStorage.selectedIndex = Math.max(0, ForgeStorage.selectedIndex - 1);
                ForgeStorage.saveTemplates();
                this.clearAndInit();
            }
        }).dimensions(margin, this.height - 27, leftW, 19).build());

        // Экран истории сообщений
        if (showHistory) {
            int histRows = Math.max(1, (this.height - 70) / 22);
            for (int i = 0; i < histRows && (i + historyScroll) < ForgeStorage.HISTORY.size(); i++) {
                ForgeStorage.HistoryEntry entry = ForgeStorage.HISTORY.get(i + historyScroll);
                String shortText = entry.rawText.length() > 45 ? entry.rawText.substring(0, 45) + "..." : entry.rawText;
                String btnText = "[" + entry.time + "] " + entry.templateName + ": " + shortText;
                this.addDrawableChild(ButtonWidget.builder(Text.literal(btnText), btn -> {
                    showHistory = false;
                    this.clearAndInit();
                    if (this.messageField != null) {
                        this.messageField.setText(entry.rawText);
                    }
                }).dimensions(mainX, 45 + i * 22, mainW, 20).build());
            }
            return;
        }

        // === ОСНОВНОЙ КОНСТРУКТОР СПРАВА ===
        int halfW = (mainW - 8) / 2;

        // Строка 1: Имя шаблона и Папка
        this.nameField = new TextFieldWidget(this.textRenderer, mainX, 42, halfW, 18, Text.literal("Name"));
        this.nameField.setText(cur.name);
        this.addDrawableChild(this.nameField);

        this.folderField = new TextFieldWidget(this.textRenderer, mainX + halfW + 8, 42, halfW, 18, Text.literal("Folder"));
        this.folderField.setText(cur.folder);
        this.addDrawableChild(this.folderField);

        // Строка 2: Режим вывода и Получатель
        int modeIdx = 0;
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(cur.mode)) modeIdx = i;
        final int currentModeIdx = modeIdx;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Mode: " + MODE_NAMES[currentModeIdx]), btn -> {
            saveFieldsToTemplate();
            cur.mode = MODES[(currentModeIdx + 1) % MODES.length];
            ForgeStorage.saveTemplates();
            this.clearAndInit();
}).dimensions(mainX, 74, halfW, 19).build());
this.targetField = new TextFieldWidget(this.textRenderer, mainX + halfW + 8, 74, halfW, 18, Text.literal("Target"));
this.targetField.setMaxLength(256);
this.targetField.setText(cur.target);
this.addDrawableChild(this.targetField);
// Строка 3: Префикс, Цвет префикса и Жирность
int prefW = Math.max(80, mainW - 185);
this.prefixField = new TextFieldWidget(this.textRenderer, mainX, 108, prefW, 18, Text.literal("Prefix"));
this.prefixField.setMaxLength(256);
this.prefixField.setText(cur.prefix);
this.addDrawableChild(this.prefixField);
this.prefixColorField = new TextFieldWidget(this.textRenderer, mainX + prefW + 4, 108, 72, 18, Text.literal("Color"));
this.prefixColorField.setText(cur.prefixColor);
this.addDrawableChild(this.prefixColorField);
this.addDrawableChild(ButtonWidget.builder(Text.literal("🎨"), btn -> {
saveFieldsToTemplate();
cur.prefixColor = nextColor(cur.prefixColor);
ForgeStorage.saveTemplates();
this.clearAndInit();
}).dimensions(mainX + prefW + 80, 108, 22, 18).build());
this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.prefixBold ? "Bold: ON" : "Bold: OFF"), btn -> {
saveFieldsToTemplate();
cur.prefixBold = !cur.prefixBold;
ForgeStorage.saveTemplates();
this.clearAndInit();
}).dimensions(mainX + prefW + 106, 108, 56, 18).build());
// Строка 4: Цвет основного текста, Жирность и Курсив
this.textColorField = new TextFieldWidget(this.textRenderer, mainX, 140, 80, 18, Text.literal("Text Color"));
this.textColorField.setText(cur.textColor);
this.addDrawableChild(this.textColorField);
this.addDrawableChild(ButtonWidget.builder(Text.literal("🎨 Color"), btn -> {
saveFieldsToTemplate();
cur.textColor = nextColor(cur.textColor);
ForgeStorage.saveTemplates();
this.clearAndInit();
}).dimensions(mainX + 84, 140, 58, 18).build());
this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.textBold ? "Bold: ON" : "Bold: OFF"), btn -> {
saveFieldsToTemplate();
cur.textBold = !cur.textBold;
ForgeStorage.saveTemplates();
this.clearAndInit();
}).dimensions(mainX + 146, 140, 68, 18).build());
this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.textItalic ? "Italic: ON" : "Italic: OFF"), btn -> {
saveFieldsToTemplate();
cur.textItalic = !cur.textItalic;
ForgeStorage.saveTemplates();
this.clearAndInit();
}).dimensions(mainX + 218, 140, 72, 18).build());
// Строка 5: Настройка таймингов для Title (показывается, если выбран не tellraw)
int msgTopY = 175;
if (!cur.mode.equals("tellraw")) {
this.fadeInField = new TextFieldWidget(this.textRenderer, mainX + 82, 172, 42, 18, Text.literal("In"));
this.fadeInField.setText(String.valueOf(cur.fadeIn));
this.addDrawableChild(this.fadeInField);
this.stayField = new TextFieldWidget(this.textRenderer, mainX + 168, 172, 42, 18, Text.literal("Stay"));
this.stayField.setText(String.valueOf(cur.stay));
this.addDrawableChild(this.stayField);
this.fadeOutField = new TextFieldWidget(this.textRenderer, mainX + 265, 172, 42, 18, Text.literal("Out"));
this.fadeOutField.setText(String.valueOf(cur.fadeOut));
this.addDrawableChild(this.fadeOutField);
msgTopY = 205;
}
// Главное поле ввода текста (без ограничений по длине)
this.messageField = new TextFieldWidget(this.textRenderer, mainX, msgTopY, mainW, 22, Text.literal("Message"));
this.messageField.setMaxLength(32767);
this.messageField.setPlaceholder(Text.literal("Enter message text (supports variables below)..."));
this.addDrawableChild(this.messageField);
this.setInitialFocus(this.messageField);
// Кнопки Сохранить и Отправить
this.addDrawableChild(ButtonWidget.builder(Text.literal("Save Template"), btn -> {
saveFieldsToTemplate();
this.clearAndInit();
}).dimensions(mainX, msgTopY + 28, 120, 21).build());
this.addDrawableChild(ButtonWidget.builder(Text.literal("Send Message (Enter)"), btn -> sendAction())
.dimensions(mainX + 126, msgTopY + 28, 155, 21).build());
}
private String nextColor(String current) {
for (int i = 0; i < COLORS.length; i++) {
if (COLORS[i].equalsIgnoreCase(current)) {
return COLORS[(i + 1) % COLORS.length];
}
}
return COLORS[0];
}
private int parseIntSafe(TextFieldWidget field, int fallback) {
if (field == null) return fallback;
try {
return Math.max(0, Integer.parseInt(field.getText().trim()));
} catch (NumberFormatException e) {
return fallback;
}
}
private void saveFieldsToTemplate() {
if (showHistory || nameField == null || ForgeStorage.TEMPLATES.isEmpty()) return;
ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
cur.name = nameField.getText().trim().isEmpty() ? "Unnamed" : nameField.getText().trim();
cur.folder = folderField.getText().trim().isEmpty() ? "General" : folderField.getText().trim();
cur.target = targetField.getText().trim().isEmpty() ? "@a" : targetField.getText().trim();
cur.prefix = prefixField.getText();
cur.prefixColor = prefixColorField.getText().trim();
cur.textColor = textColorField.getText().trim();
if (!cur.mode.equals("tellraw")) {
cur.fadeIn = parseIntSafe(fadeInField, 10);
cur.stay = parseIntSafe(stayField, 70);
cur.fadeOut = parseIntSafe(fadeOutField, 20);
}
ForgeStorage.saveTemplates();
}
private void sendAction() {
saveFieldsToTemplate();
if (messageField == null) return;
String raw = messageField.getText();
if (raw == null || raw.trim().isEmpty()) {
this.close();
return;
}
ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
String resolvedPrefix = VariableProcessor.applyVariables(cur.prefix, this.client);
String resolvedText = VariableProcessor.applyVariables(raw, this.client);
String resolvedTarget = VariableProcessor.applyVariables(cur.target, this.client);
String jsonPayload = VariableProcessor.buildJsonComponent(cur, resolvedPrefix, resolvedText);
if (this.client != null && this.client.getNetworkHandler() != null) {
if (cur.mode.equals("tellraw")) {
this.client.getNetworkHandler().sendChatCommand("tellraw " + resolvedTarget + " " + jsonPayload);
} else {
if (cur.fadeIn != 10 || cur.stay != 70 || cur.fadeOut != 20) {
this.client.getNetworkHandler().sendChatCommand(
"title " + resolvedTarget + " times " + cur.fadeIn + " " + cur.stay + " " + cur.fadeOut
);
}
if (cur.mode.equals("subtitle")) {
this.client.getNetworkHandler().sendChatCommand("title " + resolvedTarget + " title """);
}
this.client.getNetworkHandler().sendChatCommand("title " + resolvedTarget + " " + cur.mode + " " + jsonPayload);
}
}
String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
ForgeStorage.addHistory(cur.name, now, raw);
this.close();
}
@Override
public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
if (mouseX < 160) {
List filtered = getFilteredIndices();
int maxVisible = Math.max(1, (this.height - 115) / 21);
if (verticalAmount < 0 && listScroll < filtered.size() - maxVisible) {
listScroll++;
this.clearAndInit();
} else if (verticalAmount > 0 && listScroll > 0) {
listScroll--;
this.clearAndInit();
}
return true;
} else if (showHistory) {
int histRows = Math.max(1, (this.height - 70) / 22);
if (verticalAmount < 0 && historyScroll < ForgeStorage.HISTORY.size() - histRows) {
historyScroll++;
this.clearAndInit();
} else if (verticalAmount > 0 && historyScroll > 0) {
historyScroll--;
this.clearAndInit();
}
return true;
}
return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
}
@Override
public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && messageField != null && messageField.isFocused()) {
sendAction();
return true;
}
return super.keyPressed(keyCode, scanCode, modifiers);
}
@Override
public void render(DrawContext context, int mouseX, int mouseY, float delta) {
this.renderBackground(context, mouseX, mouseY, delta);
super.render(context, mouseX, mouseY, delta);
int mainX = 145 + 24;
if (showHistory) {
context.drawTextWithShadow(this.textRenderer, "Sent Message History (click to load into input):", mainX, 32, 0xFFFF55);
return;
}
ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
context.drawTextWithShadow(this.textRenderer, "Template Name:", mainX, 32, 0xAAAAAA);
context.drawTextWithShadow(this.textRenderer, "Folder / Category:", mainX + (this.width - mainX - 12) / 2 + 4, 32, 0xAAAAAA);
context.drawTextWithShadow(this.textRenderer, "Output Mode & Target (@a, @a[distance=..15], player):", mainX, 64, 0xAAAAAA);
context.drawTextWithShadow(this.textRenderer, "Prefix & Color (name or #HEX):", mainX, 98, 0xAAAAAA);
context.drawTextWithShadow(this.textRenderer, "Message Text Style:", mainX, 130, 0xAAAAAA);
int msgTopY = 175;
if (!cur.mode.equals("tellraw")) {
context.drawTextWithShadow(this.textRenderer, "Timings (ticks): FadeIn:", mainX, 177, 0x55FFFF);
context.drawTextWithShadow(this.textRenderer, "Stay:", mainX + 132, 177, 0x55FFFF);
context.drawTextWithShadow(this.textRenderer, "FadeOut:", mainX + 216, 177, 0x55FFFF);
msgTopY = 205;
}
context.drawTextWithShadow(this.textRenderer, "Message Content:", mainX, msgTopY - 11, 0x55FF55);
context.drawTextWithShadow(this.textRenderer, "Vars: {me} {nearest} {x} {y} {z} {biome} {world} {time} {rltime} {d20} {d100} {d6}", mainX, msgTopY + 55, 0x888888);
}
@Override
public void close() {
saveFieldsToTemplate();
super.close();
}
}

---

### Шаг 4. Файл для сборки на GitHub (`.github/workflows/build.yml`)
*(Убедитесь, что в файле `.github/workflows/build.yml` в корне проекта прописана `java-version: '25'` и загрузка артефактов)*

```yaml
name: Build Mod
on: [push, workflow_dispatch]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '25'
          distribution: 'temurin'
      - name: Grant execute permission for gradlew
        run: chmod +x gradlew
      - name: Build with Gradle
        run: ./gradlew build
      - uses: actions/upload-artifact@v4
        with:
          name: TitleForge-Mod
          path: build/libs/*.jar
    @Override
    protected void init() {
        if (ForgeStorage.TEMPLATES.isEmpty()) {
            ForgeStorage.TEMPLATES.add(new ForgeStorage.MessageTemplate());
            ForgeStorage.selectedIndex = 0;
        }
        if (ForgeStorage.selectedIndex >= ForgeStorage.TEMPLATES.size()) {
            ForgeStorage.selectedIndex = 0;
        }

        ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);

        int margin = 12;
        int leftW = 145;
        int mainX = leftW + margin * 2;
        int mainW = this.width - mainX - margin;

        // Верхняя панель папок
        List<String> folders = getAllFolders();
        int folderX = margin;
        for (String f : folders) {
            int btnW = Math.max(38, this.textRenderer.getWidth(f) + 12);
            if (folderX + btnW > this.width - 95) break;
            boolean active = f.equals(selectedFolder);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(active ? "[" + f + "]" : f), btn -> {
                saveFieldsToTemplate();
                selectedFolder = f;
                listScroll = 0;
                this.clearAndInit();
            }).dimensions(folderX, 8, btnW, 18).build());
            folderX += btnW + 4;
        }

        // Кнопка переключения в Историю
        this.addDrawableChild(ButtonWidget.builder(Text.literal(showHistory ? "◀ Back" : "History (" + ForgeStorage.HISTORY.size() + ")"), btn -> {
            saveFieldsToTemplate();
            showHistory = !showHistory;
            this.clearAndInit();
        }).dimensions(this.width - 92, 8, 80, 18).build());

        // Поле поиска слева
        this.searchField = new TextFieldWidget(this.textRenderer, margin, 32, leftW, 18, Text.literal("Search"));
        this.searchField.setPlaceholder(Text.literal("Search templates..."));
        this.searchField.setText(searchQuery);
        this.searchField.setChangedListener(text -> {
            searchQuery = text;
            listScroll = 0;
            this.clearAndInit();
        });
        this.addDrawableChild(this.searchField);

        // Список шаблонов слева
        List<Integer> filtered = getFilteredIndices();
        int maxVisible = Math.max(1, (this.height - 115) / 21);
        if (listScroll > Math.max(0, filtered.size() - maxVisible)) {
            listScroll = Math.max(0, filtered.size() - maxVisible);
        }

        for (int i = 0; i < maxVisible && (i + listScroll) < filtered.size(); i++) {
            int realIdx = filtered.get(i + listScroll);
            ForgeStorage.MessageTemplate tpl = ForgeStorage.TEMPLATES.get(realIdx);
            String label = (realIdx == ForgeStorage.selectedIndex ? "▶ " : "") + tpl.name;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                saveFieldsToTemplate();
                ForgeStorage.selectedIndex = realIdx;
                showHistory = false;
                this.clearAndInit();
            }).dimensions(margin, 55 + i * 21, leftW, 19).build());
        }

        // Кнопки управления списком внизу слева
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+ New"), btn -> {
            saveFieldsToTemplate();
            ForgeStorage.MessageTemplate fresh = new ForgeStorage.MessageTemplate();
            fresh.name = "Template " + (ForgeStorage.TEMPLATES.size() + 1);
            fresh.folder = selectedFolder.equals("All") ? "General" : selectedFolder;
            ForgeStorage.TEMPLATES.add(fresh);
            ForgeStorage.selectedIndex = ForgeStorage.TEMPLATES.size() - 1;
            ForgeStorage.saveTemplates();
            showHistory = false;
            this.clearAndInit();
        }).dimensions(margin, this.height - 50, 70, 19).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Clone"), btn -> {
            saveFieldsToTemplate();
            ForgeStorage.MessageTemplate copy = new ForgeStorage.MessageTemplate();
            copy.name = cur.name + " (Copy)";
            copy.folder = cur.folder;
            copy.mode = cur.mode;
            copy.target = cur.target;
            copy.prefix = cur.prefix;
            copy.prefixColor = cur.prefixColor;
            copy.prefixBold = cur.prefixBold;
            copy.textColor = cur.textColor;
            copy.textBold = cur.textBold;
            copy.textItalic = cur.textItalic;
            copy.fadeIn = cur.fadeIn;
            copy.stay = cur.stay;
            copy.fadeOut = cur.fadeOut;
            ForgeStorage.TEMPLATES.add(copy);
            ForgeStorage.selectedIndex = ForgeStorage.TEMPLATES.size() - 1;
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(margin + 74, this.height - 50, 71, 19).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Delete Template"), btn -> {
            if (ForgeStorage.TEMPLATES.size() > 1) {
                ForgeStorage.TEMPLATES.remove(ForgeStorage.selectedIndex);
                ForgeStorage.selectedIndex = Math.max(0, ForgeStorage.selectedIndex - 1);
                ForgeStorage.saveTemplates();
                this.clearAndInit();
            }
        }).dimensions(margin, this.height - 27, leftW, 19).build());

        // Экран истории сообщений
        if (showHistory) {
            int histRows = Math.max(1, (this.height - 70) / 22);
            for (int i = 0; i < histRows && (i + historyScroll) < ForgeStorage.HISTORY.size(); i++) {
                ForgeStorage.HistoryEntry entry = ForgeStorage.HISTORY.get(i + historyScroll);
                String shortText = entry.rawText.length() > 45 ? entry.rawText.substring(0, 45) + "..." : entry.rawText;
                String btnText = "[" + entry.time + "] " + entry.templateName + ": " + shortText;
                this.addDrawableChild(ButtonWidget.builder(Text.literal(btnText), btn -> {
                    showHistory = false;
                    this.clearAndInit();
                    if (this.messageField != null) {
                        this.messageField.setText(entry.rawText);
                    }
                }).dimensions(mainX, 45 + i * 22, mainW, 20).build());
            }
            return;
        }

        // === ОСНОВНОЙ КОНСТРУКТОР СПРАВА ===
        int halfW = (mainW - 8) / 2;

        // Строка 1: Имя шаблона и Папка
        this.nameField = new TextFieldWidget(this.textRenderer, mainX, 42, halfW, 18, Text.literal("Name"));
        this.nameField.setText(cur.name);
        this.addDrawableChild(this.nameField);

        this.folderField = new TextFieldWidget(this.textRenderer, mainX + halfW + 8, 42, halfW, 18, Text.literal("Folder"));
        this.folderField.setText(cur.folder);
        this.addDrawableChild(this.folderField);

        // Строка 2: Режим вывода и Получатель
        int modeIdx = 0;
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(cur.mode)) modeIdx = i;
        final int currentModeIdx = modeIdx;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Mode: " + MODE_NAMES[currentModeIdx]), btn -> {
            saveFieldsToTemplate();
            cur.mode = MODES[(currentModeIdx + 1) % MODES.length];
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX, 74, halfW, 19).build());

        this.targetField = new TextFieldWidget(this.textRenderer, mainX + halfW + 8, 74, halfW, 18, Text.literal("Target"));
        this.targetField.setMaxLength(256);
        this.targetField.setText(cur.target);
        this.addDrawableChild(this.targetField);

        // Строка 3: Префикс, Цвет префикса и Жирность
        int prefW = Math.max(80, mainW - 185);
        this.prefixField = new TextFieldWidget(this.textRenderer, mainX, 108, prefW, 18, Text.literal("Prefix"));
        this.prefixField.setMaxLength(256);
        this.prefixField.setText(cur.prefix);
        this.addDrawableChild(this.prefixField);

        this.prefixColorField = new TextFieldWidget(this.textRenderer, mainX + prefW + 4, 108, 72, 18, Text.literal("Color"));
        this.prefixColorField.setText(cur.prefixColor);
        this.addDrawableChild(this.prefixColorField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("🎨"), btn -> {
            saveFieldsToTemplate();
            cur.prefixColor = nextColor(cur.prefixColor);
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX + prefW + 80, 108, 22, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.prefixBold ? "Bold: ON" : "Bold: OFF"), btn -> {
            saveFieldsToTemplate();
            cur.prefixBold = !cur.prefixBold;
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX + prefW + 106, 108, 56, 18).build());

        // Строка 4: Цвет основного текста, Жирность и Курсив
        this.textColorField = new TextFieldWidget(this.textRenderer, mainX, 140, 80, 18, Text.literal("Text Color"));
        this.textColorField.setText(cur.textColor);
        this.addDrawableChild(this.textColorField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("🎨 Color"), btn -> {
            saveFieldsToTemplate();
            cur.textColor = nextColor(cur.textColor);
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX + 84, 140, 58, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.textBold ? "Bold: ON" : "Bold: OFF"), btn -> {
            saveFieldsToTemplate();
            cur.textBold = !cur.textBold;
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX + 146, 140, 68, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(cur.textItalic ? "Italic: ON" : "Italic: OFF"), btn -> {
            saveFieldsToTemplate();
            cur.textItalic = !cur.textItalic;
            ForgeStorage.saveTemplates();
            this.clearAndInit();
        }).dimensions(mainX + 218, 140, 72, 18).build());

        // Строка 5: Настройка таймингов для Title (показывается, если выбран не tellraw)
        int msgTopY = 175;
        if (!cur.mode.equals("tellraw")) {
            this.fadeInField = new TextFieldWidget(this.textRenderer, mainX + 82, 172, 42, 18, Text.literal("In"));
            this.fadeInField.setText(String.valueOf(cur.fadeIn));
            this.addDrawableChild(this.fadeInField);

            this.stayField = new TextFieldWidget(this.textRenderer, mainX + 168, 172, 42, 18, Text.literal("Stay"));
            this.stayField.setText(String.valueOf(cur.stay));
            this.addDrawableChild(this.stayField);

            this.fadeOutField = new TextFieldWidget(this.textRenderer, mainX + 265, 172, 42, 18, Text.literal("Out"));
            this.fadeOutField.setText(String.valueOf(cur.fadeOut));
            this.addDrawableChild(this.fadeOutField);

            msgTopY = 205;
        }

        // Главное поле ввода текста (без ограничений по длине)
        this.messageField = new TextFieldWidget(this.textRenderer, mainX, msgTopY, mainW, 22, Text.literal("Message"));
        this.messageField.setMaxLength(32767);
        this.messageField.setPlaceholder(Text.literal("Enter message text (supports variables below)..."));
        this.addDrawableChild(this.messageField);
        this.setInitialFocus(this.messageField);

        // Кнопки Сохранить и Отправить
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Save Template"), btn -> {
            saveFieldsToTemplate();
            this.clearAndInit();
        }).dimensions(mainX, msgTopY + 28, 120, 21).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Send Message (Enter)"), btn -> sendAction())
                .dimensions(mainX + 126, msgTopY + 28, 155, 21).build());
    }

    private String nextColor(String current) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i].equalsIgnoreCase(current)) {
                return COLORS[(i + 1) % COLORS.length];
            }
        }
        return COLORS[0];
    }

    private int parseIntSafe(TextFieldWidget field, int fallback) {
        if (field == null) return fallback;
        try {
            return Math.max(0, Integer.parseInt(field.getText().trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void saveFieldsToTemplate() {
        if (showHistory || nameField == null || ForgeStorage.TEMPLATES.isEmpty()) return;
        ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
        cur.name = nameField.getText().trim().isEmpty() ? "Unnamed" : nameField.getText().trim();
        cur.folder = folderField.getText().trim().isEmpty() ? "General" : folderField.getText().trim();
        cur.target = targetField.getText().trim().isEmpty() ? "@a" : targetField.getText().trim();
        cur.prefix = prefixField.getText();
        cur.prefixColor = prefixColorField.getText().trim();
        cur.textColor = textColorField.getText().trim();
        if (!cur.mode.equals("tellraw")) {
            cur.fadeIn = parseIntSafe(fadeInField, 10);
            cur.stay = parseIntSafe(stayField, 70);
            cur.fadeOut = parseIntSafe(fadeOutField, 20);
        }
        ForgeStorage.saveTemplates();
    }

    private void sendAction() {
        saveFieldsToTemplate();
        if (messageField == null) return;
        String raw = messageField.getText();
        if (raw == null || raw.trim().isEmpty()) {
            this.close();
            return;
        }

        ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
        String resolvedPrefix = VariableProcessor.applyVariables(cur.prefix, this.client);
        String resolvedText = VariableProcessor.applyVariables(raw, this.client);
        String resolvedTarget = VariableProcessor.applyVariables(cur.target, this.client);
        String jsonPayload = VariableProcessor.buildJsonComponent(cur, resolvedPrefix, resolvedText);

        if (this.client != null && this.client.getNetworkHandler() != null) {
            if (cur.mode.equals("tellraw")) {
                this.client.getNetworkHandler().sendChatCommand("tellraw " + resolvedTarget + " " + jsonPayload);
            } else {
                if (cur.fadeIn != 10 || cur.stay != 70 || cur.fadeOut != 20) {
                    this.client.getNetworkHandler().sendChatCommand(
                            "title " + resolvedTarget + " times " + cur.fadeIn + " " + cur.stay + " " + cur.fadeOut
                    );
                }
                if (cur.mode.equals("subtitle")) {
                    this.client.getNetworkHandler().sendChatCommand("title " + resolvedTarget + " title \"\"");
                }
                this.client.getNetworkHandler().sendChatCommand("title " + resolvedTarget + " " + cur.mode + " " + jsonPayload);
            }
        }

        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        ForgeStorage.addHistory(cur.name, now, raw);
        this.close();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX < 160) {
            List<Integer> filtered = getFilteredIndices();
            int maxVisible = Math.max(1, (this.height - 115) / 21);
            if (verticalAmount < 0 && listScroll < filtered.size() - maxVisible) {
                listScroll++;
                this.clearAndInit();
            } else if (verticalAmount > 0 && listScroll > 0) {
                listScroll--;
                this.clearAndInit();
            }
            return true;
        } else if (showHistory) {
            int histRows = Math.max(1, (this.height - 70) / 22);
            if (verticalAmount < 0 && historyScroll < ForgeStorage.HISTORY.size() - histRows) {
                historyScroll++;
                this.clearAndInit();
            } else if (verticalAmount > 0 && historyScroll > 0) {
                historyScroll--;
                this.clearAndInit();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && messageField != null && messageField.isFocused()) {
            sendAction();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);

        int mainX = 145 + 24;
        if (showHistory) {
            context.drawTextWithShadow(this.textRenderer, "Sent Message History (click to load into input):", mainX, 32, 0xFFFF55);
            return;
        }

        ForgeStorage.MessageTemplate cur = ForgeStorage.TEMPLATES.get(ForgeStorage.selectedIndex);
        context.drawTextWithShadow(this.textRenderer, "Template Name:", mainX, 32, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Folder / Category:", mainX + (this.width - mainX - 12) / 2 + 4, 32, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Output Mode & Target (@a, @a[distance=..15], player):", mainX, 64, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Prefix & Color (name or #HEX):", mainX, 98, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Message Text Style:", mainX, 130, 0xAAAAAA);

        int msgTopY = 175;
        if (!cur.mode.equals("tellraw")) {
            context.drawTextWithShadow(this.textRenderer, "Timings (ticks): FadeIn:", mainX, 177, 0x55FFFF);
            context.drawTextWithShadow(this.textRenderer, "Stay:", mainX + 132, 177, 0x55FFFF);
            context.drawTextWithShadow(this.textRenderer, "FadeOut:", mainX + 216, 177, 0x55FFFF);
            msgTopY = 205;
        }

        context.drawTextWithShadow(this.textRenderer, "Message Content:", mainX, msgTopY - 11, 0x55FF55);
        context.drawTextWithShadow(this.textRenderer, "Vars: {me} {nearest} {x} {y} {z} {biome} {world} {time} {rltime} {d20} {d100} {d6}", mainX, msgTopY + 55, 0x888888);
    }

    @Override
    public void close() {
        saveFieldsToTemplate();
        super.close();
    }
}
