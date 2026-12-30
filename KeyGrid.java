package com.onewave.onekey.service;

import java.util.ArrayList;
import java.util.HashMap;

/** Coordinates are in the keyboard view, never raw screen coordinates. */
final class KeyGrid {
 static int rowHeight(int width, float density, int screenDp, int rows, int toolbar,
                      int extras, int preset) {
  float desired = preset == 1 ? 45 : preset == 2 ? 60
       : Math.max(48, Math.min(55, (width / density - 4) * .141f));
  int budget = Math.round(screenDp * density * (screenDp < 480 ? .59f : .44f));
  return Math.min(Math.round(desired * density),
        Math.max(Math.round(30 * density), (budget - toolbar - extras) / rows));
 }

 static final class Cell {
  final String key;
  final int index, left, top, right, bottom;
  final float cx, cy, width, height;
  Cell(String key, int index, int l, int t, int r, int b, int padLeft, int padRight) {
   this.key = key;
   this.index = index;
   left = l; top = t; right = r; bottom = b;
   width = Math.max(1, r-l-padLeft-padRight);
   height = Math.max(1, b-t);
   cx = l+padLeft+width*.5f; cy = (t+b)*.5f;
  }
  boolean letter() {
   return key.length() == 1 && key.charAt(0) >= 'a' && key.charAt(0) <= 'z';
  }
  boolean core(float x, float y, float fraction) {
   return Math.abs(x-cx) < width*fraction && Math.abs(y-cy) < height*fraction;
  }
 }

 final ArrayList<Cell> keys = new ArrayList<>();
 final Cell[] letters = new Cell[26];
 final int width, height, gapX, gapY;
 KeyGrid(int width, int height, int gapX, int gapY) {
  this.width=width; this.height=height; this.gapX=gapX; this.gapY=gapY;
 }
 void add(Cell c) {
  keys.add(c);
  if(c.letter()) letters[c.key.charAt(0)-'a']=c;
 }
 Cell hit(float x, float y) {
  if(x<0 || x>=width || y<0 || y>=height) return null;
  for(Cell c:keys) {
   if(y>=c.top && y<c.bottom && x>=c.left && x<c.right) return c;
  }
  return null;  // The hinge in split mode is deliberately inactive.
 }
 Cell settle(Cell down, float x, float y, float upX, float upY, float travel) {
  // Never change a tap that began on the visible face. Only resolve the
  // narrow shared gutter if the finger moved into an adjacent letter's core.
  if(!down.letter() || travel>down.width*.82f) return down;
  boolean gutter = x < down.left+gapX || x >= down.right-gapX ||
                   y < down.top+gapY || y >= down.bottom-gapY;
  if(!gutter) return down;
  Cell end=hit(upX,upY);
  return end!=null && end.letter() && end.core(upX,upY,.29f) ? end : down;
 }
 static boolean glide(float travel, float pitch, int points, long millis, boolean crossed) {
  return crossed && points>=3 && millis>=80 && travel>=pitch*1.52f;
 }

 // A release can arrive before that of an older thumb. Resolve in DOWN order.
 // IDs can be re-used immediately after UP, even while a tap is queued.
 static final class Order<T> {
  final HashMap<Integer,T> fingers=new HashMap<>();
  private final ArrayList<T> pending=new ArrayList<>();
  void start(int id,T press) {
   fingers.put(id,press); pending.add(press);
  }
  T release(int id,boolean cancelled) {
   T p=fingers.remove(id);
   if(cancelled && p!=null) pending.remove(p);
   return p;
  }
  T next() {
   if(pending.isEmpty() || fingers.containsValue(pending.get(0))) return null;
   return pending.remove(0);
  }
  void clear(){fingers.clear();pending.clear();}
 }
}
