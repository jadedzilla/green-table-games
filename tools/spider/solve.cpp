// Finds deals that can be won. Beam search that can see every card.
// usage: solve <suits> <firstSeed> <lastSeed> <beam>   prints: seed move move ...  (move = f,t,n  or  D)
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cmath>
#include <vector>
#include <algorithm>
#include <unordered_set>
#include <string>
using namespace std;
typedef unsigned char u8; typedef unsigned long long u64;
struct St{ u8 c[10][60]; u8 n[10]; u8 dn[10]; u8 stock, done; float sc; int par; short mv; u64 h; }; // card = suit*16+rank, dn = face-down count
static u8 pack_[5][10];
struct Rng{ double s; Rng(double x){ s=fmod(x,2147483646.0)+1; f();f();f(); } double f(){ s=fmod(s*48271.0,2147483647.0); return s/2147483647.0; } };
static void deal(int seed,int suits,St&s){
  int b[104],k=0; for(int d=0;d<8;d++)for(int r=1;r<=13;r++)b[k++]=(d%suits)*16+r;
  Rng R(seed); for(int i=103;i>0;i--){int j=(int)(R.f()*(i+1));swap(b[i],b[j]);}
  memset(&s,0,sizeof s); k=0;
  for(int i=0;i<54;i++)s.c[i%10][s.n[i%10]++]=b[k++];
  for(int i=0;i<10;i++)s.dn[i]=s.n[i]-1;
  for(int p=0;p<5;p++)for(int i=0;i<10;i++)pack_[p][i]=b[k++];
  s.stock=5;
}
static inline int runLen(const St&s,int f){int n=s.n[f];if(!n)return 0;int k=1;while(n-k-1>=s.dn[f]&&s.c[f][n-k-1]==s.c[f][n-k]+1)k++;return k;}
static void after(St&s,int i){ if(runLen(s,i)>=13&&(s.c[i][s.n[i]-1]&15)==1){s.n[i]-=13;s.done++;} if(s.n[i]&&s.dn[i]==s.n[i])s.dn[i]--; }
static void score(St&s,int suits){
  double v=s.done*130.0; u64 h=s.stock*1099511628211ULL+s.done; u64 hs=0;
  for(int i=0;i<10;i++){
    int n=s.n[i],d=s.dn[i]; u64 q=1469598103934665603ULL+d;
    for(int j=0;j<n;j++)q=(q^s.c[i][j])*1099511628211ULL; q^=q>>29; hs+=q*q|1; // column order doesn't matter
    if(!n){v+=22;continue;}
    v-=d*9.0+(d?4:0);
    int run=1;
    for(int j=max(d,1);j<n;j++){int a=s.c[i][j-1],b=s.c[i][j]; if(j-1<d){run=1;continue;}
      if(a==b+1){run++;v+=3+run*.5;} else {run=1; if((a&15)==(b&15)+1)v-=.6; else v-=5.5;} }
    if(d==0&&(s.c[i][0]&15)==13)v+=6;
  }
  s.h=h*31+hs; s.sc=v;
}
struct Tr{int par;short mv;};
int main(int c,char**a){
  int suits=atoi(a[1]),s0=atoi(a[2]),s1=atoi(a[3]);size_t B=atoi(a[4]);
  for(int seed=s0;seed<=s1;seed++){
    St r;deal(seed,suits,r);score(r,suits);r.par=-1;
    vector<St> cur{r},nx;vector<Tr> tr{{-1,0}};vector<int> id{0};unordered_set<u64> seen;seen.reserve(B*400);seen.insert(r.h);
    int win=-1;
    for(int depth=0;depth<260&&win<0&&!cur.empty();depth++){
      nx.clear();
      for(size_t q=0;q<cur.size()&&win<0;q++){const St&s=cur[q];
        int rl[10],em=0;for(int i=0;i<10;i++){rl[i]=runLen(s,i);em+=!s.n[i];}
        auto push=[&](St&t,int mv){score(t,suits);if(!seen.insert(t.h).second)return;t.par=id[q];t.mv=mv;if(t.done==8){tr.push_back({t.par,(short)mv});win=tr.size()-1;}nx.push_back(t);};
        for(int f=0;f<10&&win<0;f++)for(int n=1;n<=rl[f]&&win<0;n++){int card=s.c[f][s.n[f]-n];bool usedE=false;
          for(int t=0;t<10&&win<0;t++){if(t==f)continue;
            if(!s.n[t]){if(usedE||n==s.n[f])continue;usedE=true;}
            else{int top=s.c[t][s.n[t]-1];if((top&15)!=(card&15)+1)continue;if(n<rl[f]&&top!=card+1)continue;}
            if(s.n[t]+n>58)continue;
            St u=s;memcpy(u.c[t]+u.n[t],u.c[f]+u.n[f]-n,n);u.n[t]+=n;u.n[f]-=n;after(u,t);after(u,f);push(u,f*200+t*20+n);
          }}
        if(s.stock&&!em&&win<0){St u=s;u.stock--;for(int i=0;i<10;i++)u.c[i][u.n[i]++]=pack_[u.stock][i];for(int i=0;i<10;i++)after(u,i);push(u,-1);}
      }
      if(win>=0)break;
      if(nx.size()>B){nth_element(nx.begin(),nx.begin()+B,nx.end(),[](const St&x,const St&y){return x.sc+(5-x.stock)*34>y.sc+(5-y.stock)*34;});nx.resize(B);}
      id.resize(nx.size());for(size_t i=0;i<nx.size();i++){tr.push_back({nx[i].par,nx[i].mv});id[i]=tr.size()-1;}
      cur.swap(nx);
    }
    if(win>=0){vector<int> m;for(int i=win;i>0;i=tr[i].par)m.push_back(tr[i].mv);reverse(m.begin(),m.end());
      printf("%d",seed);for(int x:m)if(x<0)printf(" D");else printf(" %d,%d,%d",x/200,x%200/20,x%20);puts("");fflush(stdout);}
  }
}
