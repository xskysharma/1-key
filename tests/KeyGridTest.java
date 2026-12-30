package com.onewave.onekey.service;

public final class KeyGridTest {
 static long checks;
 static void check(boolean yes){
  checks++;
  if(!yes)throw new AssertionError("Failed check "+checks);
 }
 static void board(int width,int dpi,int heightDp,boolean split){
  float density=dpi/160f;
  int margin=Math.round(2*density),gap=Math.round(2.2f*density);
  int h=KeyGrid.rowHeight(width,density,heightDp,4,Math.round(47*density),0,0);
  check(h>=Math.round(30*density)&&h<=Math.round(55*density));
  KeyGrid g=new KeyGrid(width,4*h,gap,Math.round(5*density));
  String[] rows={"qwertyuiop","asdfghjkl","⇧zxcvbnm⌫","?,☺ .↵"};
  int[][] units={{2,2,2,2,2,2,2,2,2,2},{3,2,2,2,2,2,2,2,3},{3,2,2,2,2,2,2,2,3},{3,2,2,8,2,3}};
  for(int r=0;r<4;r++){
   float step=(width-2*margin)/(split?24f:20f);
   int start=0;
   for(int j=0;j<units[r].length;j++){
    if(split&&j==units[r].length/2)start+=4;
    int left=j==0?0:margin+Math.round(start*step);
    int extra=j==0?margin:0;
    start+=units[r][j];
    int right=start==(split?24:20)?width:margin+Math.round(start*step);
    g.add(new KeyGrid.Cell(rows[r].substring(j,j+1),g.keys.size(),left,h*r,right,h*(r+1),
       extra+(r==1&&j==0?Math.round(step):0),(right==width?margin:0)+(r==1&&j==8?Math.round(step):0)));
   }
  }
  for(KeyGrid.Cell c:g.keys){
   for(int j=-4;j<=4;j++)for(int i=-4;i<=4;i++){
    float x=c.cx+i*c.width*.1f,y=c.cy+j*c.height*.1f;
    check(g.hit(x,y)==c);
    if(c.letter()&&x>=c.left+gap&&x<c.right-gap&&y>=c.top+g.gapY&&y<c.bottom-g.gapY){
     float dx=(i>=0?.44f:-.44f)*c.width;
     check(g.settle(c,x,y,x+dx,y,Math.abs(dx))==c);
    }
   }
  }
  for(int i=0;i<26;i++)check(g.letters[i]!=null);
  for(int y=0;y<4*h;y+=h/3)for(int x=0;x<width;x++){
   if(!split)check(g.hit(x,y)!=null);
   else if(y<h&&x==width/2)check(g.hit(x,y)==null);
  }
  KeyGrid.Cell q=g.letters[16],w=g.letters[22];
  check(g.hit(q.right-.01f,q.cy)==q&&g.hit(q.right,q.cy)==w);
  check(g.settle(q,q.right-1,q.cy,w.cx,w.cy,w.cx-q.right+1)==w);
  check(g.settle(q,q.right-gap-1,q.cy,w.cx,w.cy,w.cx-q.right+gap+1)==q);
  check(g.hit(width,0)==null&&g.hit(-1,0)==null&&g.hit(0,4*h)==null);
  check(g.hit(0,1.5f*h)==g.letters[0]&&g.hit(width-1,1.5f*h)==g.letters[11]);
 }
 public static void main(String[] args){
  int[][] profiles={{1080,476},{1080,455},{1080,363},{1080,380},{705,311},{720,320},{1440,640},{1768,420},{2208,420},{900,440}};
  for(int[] profile:profiles){
   board(profile[0],profile[1],805,false);
   board(profile[0],profile[1],363,true);
   board((int)(profile[0]*.81),profile[1],620,false);
  }
  check(Math.abs(KeyGrid.rowHeight(705,705f/363,790,4,91,0,0)-98)<=1);
  check(!KeyGrid.glide(50,36,12,180,true));
  check(!KeyGrid.glide(90,36,2,110,true));
  check(!KeyGrid.glide(150,36,9,40,true));
  check(KeyGrid.glide(144,36,8,140,true));
  KeyGrid.Order<Object> q=new KeyGrid.Order<>();
  Object a=new Object(),b=new Object(),c=new Object();
  q.start(8,a);q.start(3,b);q.release(3,false);check(q.next()==null);
  q.start(3,c);q.release(8,false);check(q.next()==a&&q.next()==b&&q.next()==null);
  q.release(3,false);check(q.next()==c&&q.next()==null);
  q.start(2,a);q.start(7,b);q.release(7,false);q.release(2,true);check(q.next()==b&&q.next()==null);
  q.start(5,c);q.clear();check(q.next()==null&&q.fingers.isEmpty());
  System.out.println(checks+" geometry and event assertions passed across "+profiles.length+" display profiles");
 }
}
