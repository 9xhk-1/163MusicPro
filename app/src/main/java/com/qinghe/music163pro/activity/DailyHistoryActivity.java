package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.util.DailyRecommendHistory;
import com.qinghe.music163pro.util.WatchBackButton;

import java.util.List;

/**
 * 历史日推的日期选择页（2026-12-07）。
 *
 * <p>每日推荐页的 ☰ 菜单只留「浏览历史日推」一项，点进来本页用大格子列最近 10 天，
 * 点某天回传日期给调用方切换。拆成独立页是为了不让日期把 ☰ 菜单拉得过长。</p>
 */
public class DailyHistoryActivity extends BaseWatchActivity {

    /** 回传：选中的日期串（yyyy-MM-dd）。 */
    public static final String EXTRA_RESULT_DATE = "result_date";

    private final List<String> dates = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        dates.addAll(DailyRecommendHistory.listDates());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF212121);
        root.setPadding(px(10), px(10), px(10), px(10));

        TextView title = new TextView(this);
        title.setText("历史日推");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(20));
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("点日期查看当天的推荐");
        hint.setTextColor(0x99FFFFFF);
        hint.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(12));
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, px(6), 0, px(10));
        root.addView(hint);

        GridView grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setVerticalSpacing(px(8));
        grid.setHorizontalSpacing(px(8));
        grid.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return dates.size();
            }

            @Override
            public Object getItem(int position) {
                return dates.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView cell = (TextView) convertView;
                if (cell == null) {
                    cell = new TextView(DailyHistoryActivity.this);
                    cell.setGravity(Gravity.CENTER);
                    cell.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(15));
                    cell.setTextColor(0xFFFFFFFF);
                    android.graphics.drawable.GradientDrawable bg =
                            new android.graphics.drawable.GradientDrawable();
                    bg.setColor(0xFF2D2D2D);
                    bg.setCornerRadius(com.qinghe.music163pro.util.UiKit.dp(
                            DailyHistoryActivity.this, com.qinghe.music163pro.util.UiKit.DP_CARD_RADIUS));
                    cell.setBackground(bg);
                    cell.setPadding(px(6), px(14), px(6), px(14));
                }
                cell.setText(dates.get(position));
                return cell;
            }
        });
        grid.setOnItemClickListener((parent, view, position, id) -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_RESULT_DATE, dates.get(position)));
            finish();
        });
        root.addView(grid, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        WatchBackButton.applyTitleBarInset(this, title);
    }
}
