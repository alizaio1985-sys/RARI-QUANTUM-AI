from pathlib import Path
import re, subprocess
s=Path("index.html").read_text(encoding="utf-8")
assert 'id="expertPanel"' in s and "startLive();setInterval(updateSpotReference" in s, "Expected live expert source"
def swap(a,b):
    global s
    assert s.count(a)==1, "Patch anchor: "+a[:70]
    s=s.replace(a,b,1)
swap("v0.8 • AI EXPERT • READ ONLY","v0.8.1 • ANDROID LIVE • READ ONLY")
# Forming candle from observed ticks only, kept separate from strategy bars.
swap("function expertOnQuote(q){", """let androidCandle=null;
function trackAndroidCandle(q){
  if(!q||!Number.isFinite(q.last)||!Number.isFinite(q.source_ts))return;
  let tf=+$('tf').value*60000,t=Math.floor(q.source_ts/tf)*tf,key=goldGeneration+':'+$('asset').value+':'+tf;
  let p=q.last,c=androidCandle;
  if(!c||c.key!==key||t>c.t)androidCandle={key,t,o:p,h:p,l:p,c:p};
  else if(t===c.t){c.h=Math.max(c.h,p);c.l=Math.min(c.l,p);c.c=p}
}
function expertOnQuote(q){trackAndroidCandle(q);""")
swap("let step=CV.step,latestT=a[n-1].t,right=CV.right===null?latestT+Math.max(5,Math.ceil(Math.min(180,pw*.29)/step))*tf", """let step=CV.step,latestT=a[n-1].t,liveP=live&&goldFresh&&goldTick?goldTick.last:null,forming=Number.isFinite(liveP)&&androidCandle?.key===goldGeneration+':'+$('asset').value+':'+tf&&androidCandle.t>latestT?androidCandle:null,followT=forming?.t??latestT,right=CV.right===null?followT+Math.max(2,Math.ceil(Math.min(64,pw*.12)/step))*tf""")
swap("let span=CV.span??Math.max((max-min)*1.15","if(forming&&forming.t>=left&&forming.t<=right){min=Math.min(min,forming.l);max=Math.max(max,forming.h)}if(Number.isFinite(liveP)&&followT>=left&&followT<=right){min=Math.min(min,liveP);max=Math.max(max,liveP)}let span=CV.span??Math.max((max-min)*1.15")
swap("let liveP=live&&goldFresh&&goldTick?goldTick.last:null,close=liveP??a[n-1].c;line(0,Y(close),pw,Y(close),liveP?'#54e8ed':'#8ba0bd',[2,3]);", """if(forming&&forming.t>=left&&forming.t<=right){let x=X(forming.t),p=forming.c,col=p>=forming.o?'#39e7b5':'#f4629f';if(CV.style==='line'){line(X(latestT),Y(a[n-1].c),x,Y(p),col)}else{line(x,Y(forming.h),x,Y(forming.l),col);if(CV.style==='ohlc'){line(x-step*.32,Y(forming.o),x,Y(forming.o),col);line(x,Y(p),x+step*.32,Y(p),col)}else{c.fillStyle=col;c.fillRect(x-Math.max(.5,step*.32),Math.min(Y(forming.o),Y(p)),Math.max(1,step*.64),Math.max(1,Math.abs(Y(forming.o)-Y(p))))}}}
let close=liveP??a[n-1].c;line(0,Y(close),pw,Y(close),Number.isFinite(liveP)?'#54e8ed':'#8ba0bd',[2,3]);if(forming){let x=X(forming.t);if(x>=0&&x<=pw){c.fillStyle='#54e8ed';c.beginPath();c.arc(x,Y(close),2.8,0,Math.PI*2);c.fill()}}
$('chartHint').textContent=forming?'الشمعة الحالية من التكات المستلمة منذ فتح التطبيق؛ قد تكون غير مكتملة. التحليل على الشموع المغلقة.':Number.isFinite(liveP)?'سعر لحظي من المصدر؛ بانتظار تكوّن الشمعة.':'آخر إغلاق مكتمل؛ لا يوجد سعر لحظي مؤكد.';""")
# Keep demo explicit only; use startup live logic from original page.
Path("android/assets").mkdir(parents=True,exist_ok=True)
Path("android/assets/index.html").write_text(s,encoding="utf-8")
Path("android/chart-check.js").write_text(s.split("<script>",1)[1].split("</script>",1)[0],encoding="utf-8")
subprocess.run(["node","--check","android/chart-check.js"],check=True)
