import com.onewave.onekey.GifWriter;
import java.io.*;
import javax.imageio.*;
public final class GifWriterTest {
 public static void main(String[] args)throws Exception{
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  GifWriter g=new GifWriter(out,144);
  int[] pixels=new int[144*144];
  for(int i=0;i<12;i++){
   pixels[i*144+i]=0xffff0000;pixels[144*144-1]=0xff00ff00;g.frame(pixels,7);
  }
  g.finish();
  ImageReader reader=ImageIO.getImageReadersByFormatName("gif").next();
  reader.setInput(ImageIO.createImageInputStream(new ByteArrayInputStream(out.toByteArray())));
  if(reader.getNumImages(true)!=12)throw new AssertionError();
  for(int i=0;i<12;i++){
   java.awt.image.BufferedImage frame=reader.read(i);
   if(frame.getRGB(i,i)!=0xffff0000||frame.getRGB(143,143)!=0xff00ff00||frame.getRGB(15,0)!=0)throw new AssertionError();
  }
  System.out.println("12-frame GIF decoded with transparency and colour intact");
 }
}
