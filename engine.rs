use std::sync::OnceLock;
const HINDI:&str=include_str!("hindi.txt");
fn lexicon()-> &'static Vec<&'static str>{
    static WORDS:OnceLock<Vec<&str>>=OnceLock::new();
    WORDS.get_or_init(||{
        let mut seen=std::collections::HashSet::new();
        include_str!("words.txt").split_whitespace()
            .chain(HINDI.lines().filter_map(|s|s.split_whitespace().next()))
            .filter(|w|seen.insert(*w)).collect()
    })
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
fn suggest(s:&str,glide:bool,english:bool)->String{
    let lower=s.to_ascii_lowercase();
    let prefix=lower.split(' ').last().unwrap_or("");
    if prefix.is_empty(){
        return match lower.split_whitespace().last().unwrap_or(""){
            "kaise"|"kaisi"=>"ho|hain|hai","aap"=>"kaise|kahan|kya","kya"=>"kar|hua|hai",
            "main"=>"hoon|abhi|ghar","kar"=>"rahe|raha|rahi","kal"=>"milte|subah|shaam",
            "theek"=>"hai|hoon|hain","good"=>"morning|night|evening","thank"=>"you|you so much|everyone",
            "how"=>"are|much|long","see"=>"you|you soon|you tomorrow","i"=>"am|will|have",
            _=>""}.to_owned()
    }
    if !prefix.bytes().all(|b|b.is_ascii_alphabetic()) || prefix.len()>64{return String::new()}
    let mut hits=Vec::new();
    if !english && !glide {
        for row in HINDI.lines(){
            if let Some((r,h))=row.split_once(' '){if r==prefix{hits.push((0,h))}}
        }
    }
    for &w in lexicon(){
        if english && w=="namaste"{break}
        let score=if glide {
            if w.len()<2 || w.as_bytes()[0]!=prefix.as_bytes()[0] || w.bytes().last()!=prefix.bytes().last(){continue}
            let mut it=prefix.bytes();
            let mut last=0;
            let mut miss=0;
            for c in w.bytes(){if last!=c && !it.clone().any(|x|x==c){miss+=1}
                else if last!=c {it.find(|x|*x==c);}
                last=c;
            }
            if miss>1 || prefix.len()>4*w.len(){continue}
            miss*10+prefix.len().abs_diff(w.len())
        } else if w==prefix {continue}
        else if w.starts_with(prefix){1}
        else if prefix.len()>=3 && distance(prefix.as_bytes(),w.as_bytes())==1 {2}
        else {continue};
        hits.push((score,w))
    }
    hits.sort_by_key(|x|x.0);
    hits.iter().take(3).map(|x|x.1).collect::<Vec<_>>().join("|")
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
                (_, "i")=>"I",(_,"im")=>"I’m",(_,"dont")=>"don’t",(_,"didnt")=>"didn’t",(_,"cant")=>"can’t",
                (_,"teh")=>"the",(_,"recieve")=>"receive",(_,"definately")=>"definitely",
                ("i","is"|"are")=>"am",("you"|"we"|"they","is")=>"are",
                ("he"|"she"|"it","are")=>"is",("he"|"she"|"it","have")=>"has",
                ("he"|"she"|"it","do")=>"does",_=>&token};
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
    let result=match mode{2=>proof(&s),3=>phrases(&s),_=>suggest(&s,mode&1!=0,mode&4!=0)};
    let mut len=0;
    for u in result.encode_utf16().take(cap){out.add(len).write(u);len+=1}
    len
}
#[test] fn spelling(){assert_eq!(distance(b"teh",b"the"),1);assert!(suggest("helo",false,false).contains("hello"))}
#[test] fn bilingual(){assert!(suggest("kaise",false,false).starts_with("कैसे"));assert!(suggest("aap ",false,false).starts_with("kaise"));assert!(phrases("how are you?").contains("कैसे"))}
#[test] fn fix(){assert_eq!(proof("i is here. They is fine!"),"I am here. They are fine!")}
#[test] fn path(){assert!(suggest("hgelo",true,false).contains("hello"))}
