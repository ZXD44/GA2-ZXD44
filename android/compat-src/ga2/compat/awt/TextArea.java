package ga2.compat.awt;

public class TextArea extends Component {
    private String text = "";
    public TextArea() {}
    public TextArea(String text) { this.text = text != null ? text : ""; }
    public TextArea(String text, int rows, int columns) { this(text); }
    public TextArea(String text, int rows, int columns, int scrollbars) { this(text); }
    public String getText() { return text; }
    public void setText(String t) { this.text = t != null ? t : ""; }
    public void setEditable(boolean b) {}
}
