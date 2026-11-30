package br.com.rpm.controlepix;

import android.app.*;
import android.os.*;
import android.content.*;
import android.hardware.ConsumerIrManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
 ConsumerIrManager ir; SharedPreferences prefs;
 Handler handler = new Handler(Looper.getMainLooper());
 ArrayList<Integer> codes = new ArrayList<>();
 LinearLayout root; TextView status, progress, target; ProgressBar bar; Button start, save;
 int pos=0, last=-1, freq=38000, delay=3000, mode=0, address=0; boolean running=false, extended=false;
 String key="POWER";
 final String[] keys={"POWER","MUDO","CH+","CH-","VOL+","VOL-","MENU","EXIT","↑","↓","←","→","OK","0","1","2","3","4","5","6","7","8","9","EPG","INFO"};
 final int[] addrPriority={0,1,4,8,16,20,32,64,128,255,2,3,5,7,10,15,28,48,80,96,160,224};
 final int[] cmdPriority={0x12,0x0c,0x45,0x46,0x18,0x10,0x08,0x01,0x00,0x02,0x40,0x4d,0x5a,0x15,0x19,0x1a,0x1c,0x4a,0x50,0x80};
 int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(12));return d;}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(4),dp(5),dp(4),dp(5));return t;}
 Button btn(String s,int color,Runnable r){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setAllCaps(false);b.setTextSize(14);b.setBackground(bg(color));b.setOnClickListener(v->r.run());return b;}
 void row(Button... bs){LinearLayout r=new LinearLayout(this);r.setOrientation(0);for(Button b:bs){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(52),1);p.setMargins(dp(3),dp(4),dp(3),dp(4));r.addView(b,p);}root.addView(r);}
 final int blue=0xff263c59, green=0xff19734c, red=0xff9f303e, white=0xfff1f5f9, muted=0xffa9bdd0;
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);ir=(ConsumerIrManager)getSystemService(CONSUMER_IR_SERVICE);prefs=getSharedPreferences("ir",0);freq=prefs.getInt("freq",38000);delay=prefs.getInt("delay",3000);
 ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(20),dp(14),dp(20));root.setBackgroundColor(0xff101b2a);sc.addView(root);setContentView(sc);
 TextView title=label("RPM  |  CONTROLE PIX",26,white);title.setTypeface(null,Typeface.BOLD);root.addView(title);root.addView(label("Conversor digital • infravermelho offline",15,muted));
 root.addView(label(hasIR()?"Emissor IR detectado":"Emissor IR indisponível no Android",15,hasIR()?0xff7ee0aa:0xffff9999));
 status=label("Aponte o celular somente para o PIX. Comandos experimentais podem ativar outras funções.",14,white);root.addView(status);
 row(btn("⏻  LIGAR / DESLIGAR",red,()->remote("POWER")));
 root.addView(label("BUSCA DE CÓDIGO",19,white));target=label("",15,muted);root.addView(target);
 row(btn("Busca rápida",blue,()->configure("POWER",0)),btn("Busca NEC completa",blue,()->configure("POWER",1)));
 row(btn("Endereço manual",blue,()->manualAddress()),btn("Configurações",blue,()->settings()));
 progress=label("",15,white);root.addView(progress);bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);root.addView(bar,new LinearLayout.LayoutParams(-1,dp(14)));
 start=btn("▶ Iniciar busca",green,()->{if(running)pause();else begin();});save=btn("✓ Funcionou",green,()->remember());row(start,save);
 row(btn("◀ Anterior",blue,()->previous()),btn("Repetir",blue,()->repeat()),btn("Próximo ▶",blue,()->{pause();next();}));
 root.addView(label("CONTROLE REMOTO",19,white));root.addView(label("Toque em uma tecla sem código salvo para iniciar sua configuração individual.",13,muted));
 row(btn("CH+",blue,()->remote("CH+")),btn("MUDO",blue,()->remote("MUDO")),btn("VOL+",blue,()->remote("VOL+")));
 row(btn("CH-",blue,()->remote("CH-")),btn("↑",blue,()->remote("↑")),btn("VOL-",blue,()->remote("VOL-")));
 row(btn("←",blue,()->remote("←")),btn("OK",green,()->remote("OK")),btn("→",blue,()->remote("→")));
 row(btn("MENU",blue,()->remote("MENU")),btn("↓",blue,()->remote("↓")),btn("EXIT",blue,()->remote("EXIT")));
 for(int i=1;i<=9;i+=3){String a=""+i,c=""+(i+1),d=""+(i+2);row(btn(a,blue,()->remote(a)),btn(c,blue,()->remote(c)),btn(d,blue,()->remote(d)));}
 row(btn("EPG",blue,()->remote("EPG")),btn("0",blue,()->remote("0")),btn("INFO",blue,()->remote("INFO")));
 row(btn("Configurar tecla",blue,()->{pause();new AlertDialog.Builder(this).setTitle("Escolha a tecla").setItems(keys,(d,i)->learn(keys[i])).show();}));
 root.addView(label("Desenvolvido por RPM • v1.0 experimental",12,muted));configure("POWER",0); }
 boolean hasIR(){return ir!=null&&ir.hasIrEmitter();}
 void add(int a,int c){codes.add((a<<8)|c);}
 String checkpointKey(){return "position_"+key+"_"+mode+"_"+freq+"_"+extended+"_"+(mode==2?address:0);}
 void configure(String k,int m){pause();key=k;mode=m;if(m<2)extended=false;codes.clear();last=-1;pos=0;if(m==0||m==1){LinkedHashSet<Integer> set=new LinkedHashSet<>();for(int c:cmdPriority)for(int a:addrPriority)set.add((a<<8)|c);if(m==1){for(int c:cmdPriority)for(int a=0;a<256;a++)set.add((a<<8)|c);for(int a=0;a<256;a++)for(int c=0;c<256;c++)set.add((a<<8)|c);}codes.addAll(set);}else{for(int c=0;c<256;c++)add(address,c);}pos=Math.min(prefs.getInt(checkpointKey(),0),codes.size());refresh();}
 void refresh(){if(progress==null)return;target.setText("Tecla: "+key+" • "+(mode==0?"rápida":mode==1?"NEC padrão completa":"endereço selecionado")+" • "+freq/1000+" kHz");bar.setMax(codes.size());bar.setProgress(pos);String code=last<0?"nenhum":String.format(Locale.US,"%04X",last);progress.setText(pos+" / "+codes.size()+" • "+(codes.isEmpty()?0:100.0*pos/codes.size()>=100?100:(100*pos/codes.size()))+"% • último: "+code);save.setEnabled(last>=0);start.setText(running?"Ⅱ Pausar":"▶ Iniciar busca");}
 int[] pattern(int a,int c,boolean ext){int[] bytes={a&255,ext?(a>>8)&255:(~a)&255,c,(~c)&255};int[] p=new int[67];p[0]=9000;p[1]=4500;int n=2;for(int x:bytes)for(int j=0;j<8;j++){p[n++]=560;p[n++]=((x>>j)&1)==1?1690:560;}p[n]=560;return p;}
 boolean send(int code,int f,boolean ext){if(!hasIR()){status.setText("Seu aparelho Android não disponibiliza o emissor IR.");pause();return false;}try{ConsumerIrManager.CarrierFrequencyRange[] ranges=ir.getCarrierFrequencies();if(ranges!=null&&ranges.length>0){boolean ok=false;for(ConsumerIrManager.CarrierFrequencyRange r:ranges)if(f>=r.getMinFrequency()&&f<=r.getMaxFrequency())ok=true;if(!ok)throw new IllegalArgumentException("Frequência não suportada");}ir.transmit(f,pattern(code>>>8,code&255,ext));return true;}catch(Exception e){status.setText("Falha ao transmitir: "+e.getMessage());pause();return false;}}
 void checkpoint(){prefs.edit().putInt(checkpointKey(),pos).apply();}
 void next(){if(pos>=codes.size()){pause();status.setText("Busca concluída. Selecione outro modo ou reinicie nas configurações.");return;}int v=codes.get(pos);if(send(v,freq,extended)){last=v;pos++;checkpoint();status.setText("Código transmitido. Observe o PIX e toque em Funcionou se houver a resposta desejada.");refresh();}}
 final Runnable tick=new Runnable(){public void run(){if(!running)return;next();if(running)handler.postDelayed(this,delay);}};
 void begin(){if(!hasIR()){status.setText("Emissor IR não disponível.");return;}if(pos>=codes.size()){pos=0;}running=true;refresh();handler.post(tick);}
 void pause(){running=false;handler.removeCallbacks(tick);if(start!=null)refresh();}
 void previous(){pause();pos=Math.max(0,pos-2);next();}
 void repeat(){pause();if(last>=0)send(last,freq,extended);}
 void remember(){pause();if(last<0)return;prefs.edit().putInt("key_"+key,last).putInt("f_"+key,freq).putBoolean("ext_"+key,extended).apply();status.setText("Código salvo para "+key+". Teste a tecla no controle.");}
 void remote(String k){pause();if(!prefs.contains("key_"+k)){learn(k);return;}if(send(prefs.getInt("key_"+k,0),prefs.getInt("f_"+k,38000),prefs.getBoolean("ext_"+k,false)))status.setText("Enviado: "+k);}
 void learn(String k){if(!prefs.contains("key_POWER")){if(k.equals("POWER")){configure(k,0);status.setText("Inicie a busca POWER.");}else status.setText("Encontre primeiro o código POWER para identificar o endereço do receptor.");return;}freq=prefs.getInt("f_POWER",38000);extended=prefs.getBoolean("ext_POWER",false);address=prefs.getInt("key_POWER",0)>>>8;configure(k,2);status.setText("Teste os comandos e confirme apenas quando o PIX executar "+k+". Pode ocorrer outra ação; acompanhe o aparelho.");}
 void manualAddress(){pause();EditText e=new EditText(this);e.setSingleLine();e.setHint("Ex.: 00 ou 1234");new AlertDialog.Builder(this).setTitle("Endereço NEC em hexadecimal").setMessage("Até FF: NEC padrão. Acima: NEC estendido. Serão testados 256 comandos.").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",(d,w)->{try{int a=Integer.parseInt(e.getText().toString().trim().replaceFirst("(?i)^0x",""),16);if(a<0||a>65535)throw new Exception();extended=a>255;address=a;configure(key,2);}catch(Exception ex){status.setText("Endereço inválido.");}}).show();}
 void settings(){pause();String[] opts={"Intervalo 1 segundo","Intervalo 3 segundos","Intervalo 5 segundos","Frequência 36 kHz","Frequência 38 kHz","Frequência 40 kHz","Reiniciar busca atual"};new AlertDialog.Builder(this).setTitle("Configurações").setItems(opts,(d,i)->{if(i<3){delay=new int[]{1000,3000,5000}[i];prefs.edit().putInt("delay",delay).apply();status.setText("Intervalo: "+delay/1000+" s");}else if(i<6){freq=new int[]{36000,38000,40000}[i-3];prefs.edit().putInt("freq",freq).apply();configure(key,mode);}else{pos=0;last=-1;checkpoint();refresh();}}).show();}
 @Override protected void onPause(){super.onPause();pause();}
}
