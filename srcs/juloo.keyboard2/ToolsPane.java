package juloo.keyboard2;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The tools panel that the grid button on the toolbar opens. */
public final class ToolsPane
{
  public interface Callback
  {
    /** [id] is one of the ids in [TOOLS]. */
    void tool_clicked(String id);
    void close_tools();
  }

  private static final class Tool
  {
    final String id; final int icon; final int label; final boolean ready;
    Tool(String id, int icon, int label, boolean ready)
    { this.id = id; this.icon = icon; this.label = label; this.ready = ready; }
  }

  private static final Tool[] TOOLS = new Tool[]{
    new Tool("mic", R.drawable.ic_tool_mic, R.string.tool_mic, true),
    new Tool("settings", R.drawable.ic_tool_size, R.string.tool_settings, true),
    new Tool("clipboard", R.drawable.ic_tool_clipboard, R.string.tool_clipboard, true),
    new Tool("decor", R.drawable.ic_tool_decor, R.string.tool_decor, true),
    new Tool("text_tools", R.drawable.ic_tool_edit_text, R.string.tool_text_tools, true),
    new Tool("gif", R.drawable.ic_tool_grid, R.string.tool_gif, true),
    new Tool("edit_text", R.drawable.ic_tool_edit_text, R.string.tool_edit_text, true),
    new Tool("translate", R.drawable.ic_tool_translate, R.string.tool_translate, true),
    new Tool("share", R.drawable.ic_tool_share, R.string.tool_share, false),
    new Tool("size", R.drawable.ic_tool_size, R.string.tool_size, true),
    new Tool("general", R.drawable.ic_tool_general, R.string.tool_general, true),
    new Tool("calc", R.drawable.ic_tool_edit_text, R.string.tool_calc, true),
    new Tool("counter", R.drawable.ic_tool_edit_text, R.string.tool_counter, true),
    new Tool("date", R.drawable.ic_tool_general, R.string.tool_date, true),
    new Tool("privacy", R.drawable.ic_tool_size, R.string.tool_privacy, true),
    new Tool("backup", R.drawable.ic_tool_share, R.string.tool_backup, true),
    new Tool("onehand", R.drawable.ic_tool_size, R.string.tool_one_handed, true),
  };

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;

  public ToolsPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _root.setLayoutParams(new ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    build();
  }

  public View view() { return _root; }

  private void build()
  {
    _root.removeAllViews();
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.tools_title);
    title.setTextSize(16);
    title.setTextColor(PanelColors.label(_context));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView back = new TextView(_context);
    back.setText(R.string.decor_back);
    back.setTextSize(16);
    back.setPadding(dp(12), dp(6), dp(12), dp(6));
    back.setTextColor(PanelColors.label(_context));
    back.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_tools(); }
    });
    header.addView(back);
    _root.addView(header);

    LinearLayout row = null;
    for (int i = 0; i < TOOLS.length; i++)
    {
      if (i % 2 == 0)
      {
        row = new LinearLayout(_context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(6), dp(2), dp(6), dp(2));
        _root.addView(row);
      }
      row.addView(cell(TOOLS[i]));
    }
    if (row != null && TOOLS.length % 2 == 1)
    {
      View filler = new View(_context);
      filler.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      row.addView(filler);
    }
  }

  private View cell(final Tool tool)
  {
    LinearLayout cell = new LinearLayout(_context);
    cell.setOrientation(LinearLayout.HORIZONTAL);
    cell.setGravity(Gravity.CENTER_VERTICAL);
    cell.setPadding(dp(12), dp(10), dp(12), dp(10));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(4), dp(3), dp(4), dp(3));
    cell.setLayoutParams(lp);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(PanelColors.card(_context));
    bg.setCornerRadius(dp(18));
    cell.setBackground(bg);
    ImageView icon = new ImageView(_context);
    icon.setImageResource(tool.icon);
    icon.setColorFilter(PanelColors.label(_context));
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(20), dp(20));
    ilp.setMarginEnd(dp(8));
    icon.setLayoutParams(ilp);
    cell.addView(icon);
    TextView label = new TextView(_context);
    label.setText(tool.ready ? tool.label : R.string.tool_coming);
    label.setTextSize(14);
    label.setTextColor(_context.getResources().getColor(
          tool.ready ? R.color.tool_text : R.color.tool_text_dim));
    cell.addView(label);
    if (!tool.ready)
      cell.setAlpha(0.55f);
    cell.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        if (tool.ready)
          _callback.tool_clicked(tool.id);
      }
    });
    return cell;
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
