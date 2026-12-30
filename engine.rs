use std::sync::OnceLock;
use std::collections::HashSet;
const HINDI:&str=include_str!("hindi.txt");
struct Lex {words:Vec<&'static str>,known:HashSet<&'static str>, paths:Vec<Vec<usize>>}
fn lex(en:bool)-> &'static Lex {
    static L:[OnceLock<Lex>;2]=[OnceLock::new(),OnceLock::new()];
    L[en as usize].get_or_init(||{
        let mut known=HashSet::new();
        let mut paths=vec![Vec::new();676];
        let mut words=Vec::new();
        for w in include_str!("words.txt").split_whitespace()
           .chain(HINDI.lines().filter(|_|!en).filter_map(|s|s.split_whitespace().next()))
           .chain(include_str!("out/english.txt").split_whitespace()){
            if w.len()>25 || !w.bytes().all(|b|b.is_ascii_lowercase())|| !known.insert(w){continue}
            if w.len()>=2 {paths[bucket(w)].push(words.len());}
            words.push(w);
        }
        Lex{words,known,paths}
    })
}
fn bucket(w:&str)->usize{
    let b=w.as_bytes();(b[0]-97) as usize*26+(b[b.len()-1]-97) as usize
}
fn xy(c:u8)->(f32,f32){
 let i=b"qwertyuiopasdfghjklzxcvbnm".iter().position(|&b|b==c).unwrap_or(0);
 if i<10{(i as f32,0.)}else if i<19{(i as f32-9.5,1.35)}else{(i as f32-17.5,2.7)}
}
fn cost(a:u8,b:u8)->f32{let (x,y)=xy(a);let (u,v)=xy(b);(x-u).powi(2)+(y-v).powi(2)}
// Match ordered key-centre traces with dynamic time warping. Skipping intervening
// keys is cheaper than missing a target. Repeated letters need no extra motion.
fn glide(trace:&str,en:bool)->String{
 let l=lex(en);
 let mut hits=vec![];
 for &i in &l.paths[bucket(trace)]{
    let w=l.words[i];
    if w.len()>trace.len()+3 || trace.len()>w.len()*5 {continue}
    let mut row=[1e5f32;32];row[0]=0.;
    for a in trace.bytes(){
        let mut next=[1e5f32;32];
        for (j,b) in w.bytes().enumerate(){
            let d=cost(a,b);
            let skip=if j>0 && w.as_bytes()[j-1]==b {0.}else{1.1};
            next[j+1]=(row[j]+d).min(row[j+1]+0.22).min(next[j]+skip+d*0.35);
        }
        row=next;
    }
    let score=row[w.len()]+(i as f32+1.).ln()*0.085;
    hits.push((score,w));
 }
 hits.sort_by(|a,b|a.0.total_cmp(&b.0));
 hits.into_iter().take(3).map(|p|p.1).collect::<Vec<_>>().join("|")
}
// Bounded edit distance. Adjacent swaps count as one mistake.
fn distance(a:&[u8],b:&[u8])->usize{
    if a.len().abs_diff(b.len())>2 || b.len()>31{return 99}
    let mut prev=[0usize;32];
    let mut old=prev;
    for j in 0..=b.len(){prev[j]=j}
    for (i,x) in a.iter().enumerate(){
        let mut next=[0usize;32];next[0]=i+1;
        for (j,y) in b.iter().enumerate(){
            next[j+1]=(1+prev[j+1].min(next[j])).min(prev[j]+usize::from(x!=y));
            if i>0 && j>0 && a[i-1]==*y && b[j-1]==*x {next[j+1]=next[j+1].min(old[j-1]+1)}
        }
        old=prev;prev=next;
    }
    prev[b.len()]
}
fn common(w:&str)->&str{
 match w{
 "teh"=>"the","adn"=>"and","thsi"=>"this","taht"=>"that","helo"|"helllo"=>"hello","wrold"=>"world",
 "recieve"=>"receive","definately"=>"definitely","becuase"=>"because","wierd"=>"weird","dont"=>"don't",
 "wontt"=>"won't","didnt"=>"didn't","isnt"=>"isn't","youre"=>"you're","im"=>"I'm","ive"=>"I've",
 "suggestgions"|"suggesgions"|"sugestions"=>"suggestions","kdyboard"|"keybaord"|"keybord"=>"keyboard",
 "typlng"|"typin"|"typign"=>"typing","pressef"=>"pressed","msjor"=>"major","nssd"=>"need",
 "ckrrection"|"corrction"=>"correction","aofking"|"workign"=>"working","langauge"=>"language",
 "pleasw"=>"please","thnaks"=>"thanks","giod"=>"good","mornign"=>"morning",_=>""}
}
fn correct(input:&str,en:bool)->String{
 let w=input.to_ascii_lowercase();
 if w.len()>25 || !w.bytes().all(|b|b.is_ascii_lowercase()) || w.len()>22{return String::new()}
 if !common(&w).is_empty(){return common(&w).to_string()}
 let l=lex(en);
 if w.len()<5 || l.known.contains(w.as_str()){return String::new()}
 let mut found="";
 for &s in l.words.iter().take(7500){
    if s.len()!=w.len()||distance(s.as_bytes(),w.as_bytes())!=1{continue}
    let diff:Vec<_>=s.bytes().zip(w.bytes()).filter(|(a,b)|a!=b).collect();
    if diff.len()==1 && cost(diff[0].0,diff[0].1)>2.2{continue}
    if !found.is_empty(){return String::new()}
    found=s
 }
 found.to_string()
}
fn suggest(s:&str,swipe:bool,en:bool)->String{
 let lower=s.to_ascii_lowercase();
 let p=lower.rsplit(|c:char|!c.is_ascii_alphabetic()).next().unwrap_or("");
 if !en&&!swipe {if let Some(s)=conversation(&lower,p){return s}}
 if p.is_empty(){
   return match lower.split_whitespace().last().unwrap_or(""){
     "kaise"|"kaisi" if !en=>"ho|hain|hai","aap" if !en=>"kaise|kahan|kya","kya" if !en=>"kar|hua|hai",
     "main" if !en=>"hoon|abhi|ghar","kar" if !en=>"rahe|raha|rahi","kal" if !en=>"milte|subah|shaam",
     "theek" if !en=>"hai|hoon|hain","namaste" if !en=>"ji|aap|dost","good"=>"morning|night|evening",
     "thank"=>"you|you so much|everyone","how"=>"are|much|long","see"=>"you|you soon|you tomorrow",
     "i"=>"am|will|have","are"=>"you|we|they","you"=>"are|can|have","i'm"=>"going|fine|here",_=>""}.to_owned()
 }
 if p.len()>64{return String::new()}
 if swipe{return glide(p,en)}
 let prev=lower[..lower.len()-p.len()].split_whitespace().last().unwrap_or("");
 if p.len()==1 {
   let pair=match (prev,p){
    ("hi"|"hello"|"hey","h")=>"how|ho",
    ("how","a")=>"are|about",("thank","y")=>"you|you so much",
    ("good","m")=>"morning|mate",("see","y")=>"you|you soon",
    ("kaise","h") if !en=>"ho|hain",("aap","k") if !en=>"kaise|kahan",
    (_,"h")=>"hi|how",(_,"i")=>"is|in",(_,"t")=>"the|to",(_,"w")=>"what|when",
    _=>""
   };
   if !pair.is_empty(){return format!("{p}|{pair}")}
 }
 let mut out=Vec::new();
 if !en {
   let choices=match p{
    "nama"|"namas"|"namast"=>"namaste|नमस्ते|namaskar",
    "namaste"=>"नमस्ते|namaste ji|namaste dost",
    "namaskar"=>"नमस्कार|namaskar ji",
    "kais"=>"kaise|kaisa|kaisi",
    "kaise"=>"कैसे|kaise ho|kaise hain",
    "kaisi"=>"कैसी|kaisi ho|kaisi hain",
    "kaisa"=>"कैसा|kaisa hai|kaisa tha",
    "aap"=>"आप|aap kaise|aap kya",
    "kya"=>"क्या|kya hua|kya kar",
    "kahan"=>"कहाँ|kahan ho|kahan hai",
    "theek"=>"ठीक|theek hai|theek hoon",
    "nahi"|"nhi"=>"नहीं|nahi hai|nahi hua",
    "bahut"=>"बहुत|bahut achha|bahut accha",
    "mujhe"=>"मुझे|mujhe bhi|mujhe nahi",
    "kal"=>"कल|kal milte|kal subah",
    "raha"=>"रहा|raha hai|raha hoon",
    "rahe"=>"रहे|rahe ho|rahe hain",
    "rahi"=>"रही|rahi hai|rahi hoon",
    _=>""
   };
   if !choices.is_empty(){return choices.to_owned()}
 }
 if !en {
    for row in HINDI.lines(){if let Some((r,h))=row.split_once(' '){if r==p{out.push(h)}}}
 }
 if !common(p).is_empty(){out.push(common(p))}
 let l=lex(en);
 let known=l.known.contains(p);
 let mut ranked=Vec::new();
 for (i,&w) in l.words.iter().enumerate(){
   if w==p||out.contains(&w){continue}
   if w.starts_with(p){ranked.push((i.min(100000)+w.len().abs_diff(p.len())*18,w));}
   else if p.len()>=3 && i<12000 && !known && w.as_bytes()[0]==p.as_bytes()[0] && distance(p.as_bytes(),w.as_bytes())==1{
      ranked.push((i+if p.len()>4{100}else{1800},w));
   }
 }
 if p.len()==1 {out.insert(0,p)}
 if ranked.len()>3 {ranked.select_nth_unstable(3);ranked.truncate(3);}
 ranked.sort_unstable();
 out.extend(ranked.iter().map(|v|v.1).take(3-out.len()));
 out.join("|")
}
fn proof(s:&str)->String{
    let mut out=String::new();
    let mut last=String::new();
    let mut token=String::new();
    for c in s.chars().chain(std::iter::once('\0')){
        if c.is_alphabetic() || c=='\'' {token.push(c);continue}
        if !token.is_empty(){
            let lower=token.to_ascii_lowercase();
            let fix=match (last.as_str(),lower.as_str()){
                (_, "i")=>"I",(_,"im")=>"I’m",("he"|"she"|"it","dont")=>"doesn’t",(_,"dont")=>"don’t",(_,"didnt")=>"didn’t",(_,"cant")=>"can’t",
                (_,"teh")=>"the",(_,"recieve")=>"receive",(_,"definately")=>"definitely",
                ("i","is"|"are")=>"am",("you"|"we"|"they","is")=>"are",
                ("he"|"she"|"it","are")=>"is",("he"|"she"|"it","have")=>"has",
                ("he"|"she"|"it","do")=>"does",
                ("he"|"she"|"it","don't")=>"doesn’t",
                ("i"|"we"|"they"|"you","doesn't"|"doesnt")=>"don’t",
                ("i"|"we"|"they"|"you","has")=>"have",
                ("you"|"we"|"they","was")=>"were",
                ("can"|"could"|"should"|"will"|"would"|"must","has"|"had")=>"have",
                ("did"|"didn't","went")=>"go",("did"|"didn't","saw")=>"see",
                ("did"|"didn't","knew")=>"know",("did"|"didn't","took")=>"take",
                ("did"|"didn't","came")=>"come",("did"|"didn't","said")=>"say",
                ("did"|"didn't","made")=>"make",("did"|"didn't","wrote")=>"write",
                _=>&token};
            out.push_str(fix);last=lower;token.clear()
        }
        if c!=' ' {last.clear()}
        if c!='\0' {out.push(c)}
    }
    out
}
fn phrases(s:&str)->String{
    for line in include_str!("phrases.txt").lines(){
        let p:Vec<_>=line.split('|').collect();
        if p.iter().any(|w|w.eq_ignore_ascii_case(s.trim().trim_end_matches(['?','!','.','।']))){
            return p.iter().filter(|w|!w.eq_ignore_ascii_case(s.trim())).copied().collect::<Vec<_>>().join("|")
        }
    }
    String::new()
}
#[no_mangle]
pub unsafe extern "C" fn predict(p:*const u16,n:usize,mode:i32,out:*mut u16,cap:usize)->usize{
    if n>1500 || p.is_null() || out.is_null(){return 0}
    let s=String::from_utf16_lossy(std::slice::from_raw_parts(p,n));
    let result=match mode{16=>decode(&s,false),20=>decode(&s,true),8=>correct(&s,false),12=>correct(&s,true),2=>proof(&s),3=>phrases(&s),_=>suggest(&s,mode&1!=0,mode&4!=0)};
    let mut len=0;
    for u in result.encode_utf16().take(cap){out.add(len).write(u);len+=1}
    len
}
#[test] fn spelling(){assert_eq!(distance(b"teh",b"the"),1);assert!(suggest("helo",false,false).contains("hello"))}
#[test] fn bilingual(){assert!(suggest("kaise",false,false).starts_with("कैसे"));assert!(suggest("aap ",false,false).starts_with("kaise"));assert!(phrases("how are you?").contains("कैसे"))}
#[test] fn fix(){assert_eq!(proof("i is here. They is fine!"),"I am here. They are fine!")}
#[test] fn path(){assert!(suggest("hgelo",true,false).contains("hello"))}
#[test] fn regressions(){
 assert_eq!(correct("teh",false),"the");
 assert_eq!(correct("kaise",false),"");
 assert_eq!(correct("keybaord",true),"keyboard");
 assert_eq!(suggest("namas",false,false),"namaste|नमस्ते|namaskar");
 assert_eq!(suggest("hello, namas",false,false),suggest("namas",false,false));
 assert!(suggest("hello",true,false).starts_with("hello"));
 assert!(lex(true).words.len()>20000);
 assert_eq!(suggest("kaise",false,false),"कैसे|kaise ho|kaise hain");
 assert!(suggest("namaskar",false,false).starts_with("नमस्कार"));
 assert!(glide("tyuio",false).starts_with("to"));
}
// Coordinates come from actual key centres, including gaps in split mode.
type Point=(f32,f32);
fn sq(a:Point,b:Point)->f32{(a.0-b.0).powi(2)+(a.1-b.1).powi(2)}
fn shape(points:&[Point])->([Point;32],f32){
 let mut out=[points[0];32];
 let length=points.windows(2).map(|w|sq(w[0],w[1]).sqrt()).sum::<f32>();
 let mut done=0.;let mut n=1;
 for w in points.windows(2){
  let d=sq(w[0],w[1]).sqrt();if d<0.0001{continue}
  while n<32 && length*n as f32/31.<=done+d{
   let t=(length*n as f32/31.-done)/d;
   out[n]=(w[0].0+t*(w[1].0-w[0].0),w[0].1+t*(w[1].1-w[0].1));n+=1;
  }
  done+=d;
 }
 out[n..].fill(*points.last().unwrap());(out,length)
}
fn gesture(keys:&[Point],raw:&[Point],en:bool)->String{
 if keys.len()!=26||raw.len()<2{return String::new()}
 let (trace,len)=shape(raw);if len<1.15{return String::new()}
 let l=lex(en);let mut hits=Vec::new();
 for a in 0..26{
  let start=sq(keys[a],trace[0]);if start>1.25{continue}
  for b in 0..26{
   let end=sq(keys[b],trace[31]);if end>1.25{continue}
   for &idx in &l.paths[26*a+b]{
    let word=l.words[idx];let mut path=[(0.,0.);26];
    for (j,c) in word.bytes().enumerate(){path[j]=keys[(c-97) as usize];}
    let (ideal,d)=shape(&path[..word.len()]);if d<0.5 || (d-len).abs()>len*0.6+1.0{continue}
    let mut error=0.;
    for j in 0usize..32{
     let mut best=f32::INFINITY;
     for k in j.saturating_sub(2)..=(j+2).min(31){
      best=best.min(sq(trace[j],ideal[k])+0.018*(j.abs_diff(k) as f32));
     }
     error+=best.min(5.);
    }
    let score=error/32.+0.38*(start+end)+0.12*(d-len).abs()+0.035*(1.+idx as f32).ln();
    if score<2.1{hits.push((score,word))}
   }
  }
 }
 hits.sort_by(|a,b|a.0.total_cmp(&b.0));
 hits.into_iter().take(3).map(|x|x.1).collect::<Vec<_>>().join("|")
}
fn decode(input:&str,en:bool)->String{
 let numbers:Vec<f32>=input.split(',').filter_map(|n|n.parse::<i32>().ok().map(|v|v as f32/100.)).collect();
 let points:Vec<Point>=numbers.chunks_exact(2).map(|p|(p[0],p[1])).collect();
 if points.len()<28{return String::new()}
 gesture(&points[..26],&points[26..],en)
}
#[test] fn actual_paths(){
 let keys:Vec<_>=(b'a'..=b'z').map(xy).collect();
 for w in ["hello","kaise","namaste","keyboard","world","to"]{
  let mut p:Vec<_>=w.bytes().map(xy).collect();
  p[0].0+=0.12;p.last_mut().unwrap().1+=0.12;
  assert_eq!(gesture(&keys,&p,false).split('|').next(),Some(w),"{}",w);
 }
 let mut p:Vec<_>="hello".bytes().map(xy).collect();p.last_mut().unwrap().0+=0.52;
 assert!(gesture(&keys,&p,false).split('|').any(|s|s=="hello"));
}

#[test] fn grammar_pairs(){
 assert_eq!(proof("She dont know. They was here. Did he go?"),"She doesn’t know. They were here. Did he go?");
 assert_eq!(proof("I did went. You has time."),"I did go. You have time.");
}

#[test] fn contextual_strip(){assert_eq!(suggest("Hi h",false,false),"h|how|ho");assert_eq!(suggest("H",false,true),"h|hi|how");assert_eq!(suggest("kaise h",false,false),"h|ho|hain");}

// Use the longest matching phrase. Keep the literal prefix and never auto-apply a completion.
fn conversation(text:&str,p:&str)->Option<String>{
 let left=&text[..text.len()-p.len()];
 let mut it=left.split_whitespace().rev();
 let mut next=||it.next().unwrap_or("").trim_matches(|c:char|!c.is_ascii_alphabetic());
 let last=next();let prior=next();let third=next();
 let pool=match (third,prior,last){
  (_,"aap","kaise"|"kaisi")=>"hain ho the",
  (_,"tum","kaise"|"kaisi")=>"ho the aaye",
  (_,"main"|"mai","theek"|"thik")=>"hoon hu hun",
  (_,"kya","kar"|"kr")=>"rahe rahi raha rhe rha rhi",
  ("main"|"mai",_, "raha"|"rahi"|"rha"|"rhi")=>"hoon hu hun",
  ("aap",_,"rahe"|"rahi")=>"hain ho the",
  (_,"koi","baat")=>"nahi nahin nhi",
  (_,"milte","hain")=>"kal phir jaldi",
  (_,"ghar","pahunch")=>"gaya gaye gayi",
  (_,"kal","kitne")=>"baje log din",
  (_,"aaj","ka")=>"plan din mausam",
  (_,"kya","haal")=>"hai hain chaal",
  (_,"bahut","achha"|"accha")=>"hai laga tha",
  (_,"aap","kahan"|"kaha")=>"hain ho rehte",
  (_,_,w)=>match w{
   "aap"|"ap"=>"kaise kahan kya kab kaun bhi abhi",
   "tum"|"tumne"=>"kya kahan kaise kab bhi abhi",
   "main"|"mai"|"mein"=>"hoon abhi ghar bhi kal theek aa office kar",
   "mujhe"|"muje"=>"bhi nahi lagta pata batao ek",
   "aaj"=>"kya ka kal raat subah shaam office",
   "kal"=>"milte subah shaam kya kitne office aana",
   "kya"|"kyaaa"=>"kar hua hai haal baat chal plan",
   "kaha"|"kahan"|"kidhar"=>"ho hai ja rahe se tak",
   "kab"=>"tak aa aoge miloge hai se",
   "kaise"|"kaisi"|"kese"=>"ho hain hai chal kare karna",
   "abhi"=>"tak nahi aaya ghar kar office",
   "ghar"=>"par aa ja pahunch pe kab",
   "pahunch"|"pohanch"=>"gaya gaye gayi jaunga kar",
   "kar"|"kr"=>"rahe raha rahi do dena lo sakte",
   "raha"|"rha"=>"hoon hai tha hu hun",
   "rahi"|"rhi"=>"ho hai hoon thi hu",
   "rahe"|"rhe"=>"ho hain the hai",
   "nahi"|"nhi"|"nahin"=>"hai pata hua hoon aaya kar",
   "haan"|"han"|"haa"=>"ji bhai bilkul theek bolo",
   "theek"|"thik"=>"hai hoon hain ho tha",
   "koi"=>"baat nahi hai bhi",
   "bahut"|"bohot"|"bht"=>"achha badhiya accha zyada shukriya",
   "aur"=>"batao kya aap tum kaise",
   "chalo"=>"theek milte phir ghar",
   "milte"=>"hain hai kal phir",
   "mera"|"aapka"|"tumhara"=>"naam ghar phone number",
   "call"=>"kar karo me karna karunga",
   "message"|"msg"=>"kar karna bhej karo",
   "office"=>"mein se ja kab pahunch",
   "khana"=>"kha khaya ban gaya",
   "bhai"=>"kya kaise kal tu sun",
   "kitne"=>"baje din log paise",
   "baje"=>"tak milte aa aana",
   "mat"=>"kar karo jaana bhoolna",
   "jaldi"=>"aao karo aa milte",
   "pata"=>"hai nahi tha chalega",
   "lag"=>"raha rahi rahe",
   "chal"=>"raha rahi rahe theek",
   "baat"=>"kar karo nahi hui",
   "shukriya"=>"ji bhai dost",
   "dil"=>"se mein ki",
   "aana"=>"hai padega kal zaroor",
   "ho"=>"gaya kya na raha",
   "yaad"=>"hai aa rakhna",
   _=>""
  }
 };
 if p.is_empty(){return if text.ends_with(char::is_whitespace)&&!pool.is_empty(){Some(pool.split_whitespace().take(3).collect::<Vec<_>>().join("|"))}else{None}}
 let mut hit=vec![p];
 for word in pool.split_whitespace(){
  if word!=p&&word.starts_with(p){hit.push(word);if hit.len()==3{break}}
 }
 if hit.len()==1{return None}
 Some(hit.join("|"))
}
#[test] fn mixed_phrases(){
 assert_eq!(suggest("Aap kaise ",false,false),"hain|ho|the");
 assert_eq!(suggest("tum kya kr r",false,false),"r|rahe|rahi");
 assert_eq!(suggest("main ja raha ",false,false),"hoon|hu|hun");
 assert_eq!(suggest("koi baat n",false,false),"n|nahi|nahin");
 assert!(!suggest("aap kaise ",false,true).contains("hain"));
}
