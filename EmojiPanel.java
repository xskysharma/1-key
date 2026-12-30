package com.onewave.onekey;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import java.util.*;
import java.util.function.Consumer;
public final class EmojiPanel {
 static volatile String[][] data;
 public static synchronized String[][] load(Style u){
  if(data==null){
   String[] lines=Languages.read(u.c,"emoji.txt").split("\n");
   String[][] result=new String[lines.length][];
   for(int i=0;i<lines.length;i++)result[i]=lines[i].split("\t",4);
   data=result;
  }
  return data;
 }
 public static void open(Style u,LinearLayout panel,boolean save,Consumer<String> send){
  String[][] all=load(u);LinkedHashSet<String> groups=new LinkedHashSet<>();groups.add("Smileys & Emotion");groups.add("New");
  HashSet<String> stars=new HashSet<>();if(save){groups.add("Favourites");stars.addAll(u.p.getStringSet("faces",Collections.emptySet()));}
  for(String[] row:all)if(row.length==4)groups.add(row[0]);
  HorizontalScrollView tabs=new HorizontalScrollView(u.c);tabs.setHorizontalScrollBarEnabled(false);
  LinearLayout bar=u.line(false);tabs.addView(bar);panel.addView(tabs,-1,u.dp(41));
  int size=u.p.getInt("emojiSize",26);GridView grid=new GridView(u.c);grid.setColumnWidth(u.dp(size+17));grid.setNumColumns(GridView.AUTO_FIT);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
  grid.setVerticalSpacing(u.dp(2));grid.setGravity(Gravity.CENTER);u.add(panel,grid,1,0,0);
  ArrayList<String[]> rows=new ArrayList<>();Paint font=new Paint();font.setTextSize(u.dp(25));
  BaseAdapter list=new BaseAdapter(){
   public int getCount(){return rows.size();}
   public Object getItem(int i){return rows.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View old,ViewGroup root){
    TextView t=old==null?u.label("",25,u.ink):(TextView)old;String[] row=rows.get(i);
    EmojiArt.bind(t,u,row[2],size);if(t.getText().length()>0)t.setTextSize(size);
    t.setMaxLines(3);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setContentDescription(row[3]);
    t.setLayoutParams(new AbsListView.LayoutParams(-1,u.dp(size+22)));return t;
   }
  };
  TextView empty=u.label("Hold an emoji to save it here",15,u.sub);
  empty.setVisibility(View.GONE);u.add(panel,empty,1,0,0);grid.setEmptyView(empty);
  grid.setAdapter(list);grid.setOnItemClickListener((p,v,i,id)->send.accept(rows.get(i)[2]));
  grid.setOnItemLongClickListener((p,v,i,id)->{
   String emoji=rows.get(i)[2],message=rows.get(i)[3];
   if(save){
    if(stars.remove(emoji))message="Removed from favourites";
    else if(stars.size()<100){stars.add(emoji);message="Saved · "+message;}
    else message="Favourites full";
    u.p.edit().putStringSet("faces",stars).apply();
    if(bar.getChildAt(2).getBackground()!=null)bar.getChildAt(2).performClick();
   }
   Toast.makeText(u.c,message,Toast.LENGTH_SHORT).show();return true;
  });
  for(String group:groups){
   String shortName=group.split(" & ")[0];TextView tab=u.label(shortName,14,u.ink);tab.setPadding(u.dp(12),0,u.dp(12),0);
   tab.setOnClickListener(v->{
    for(int i=0;i<bar.getChildCount();i++)bar.getChildAt(i).setBackground(null);
    tab.setBackground(u.box(u.tint,22));rows.clear();
    for(String[] row:all)if(row.length==4&&(group.equals("Favourites")?stars.contains(row[2]):group.equals("New")?row[1].equals("E18.0"):row[0].equals(group)))rows.add(row);
    list.notifyDataSetChanged();grid.setSelection(0);
   });bar.addView(tab,-2,u.dp(39));
  }
  bar.getChildAt(0).performClick();
 }
}
