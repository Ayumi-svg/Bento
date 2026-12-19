package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.Reputation.Reason;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

final class ServiceView {
    // A clockwise sweep of pixel beads, starting at noon.
    static void ring(GuiGraphics g,Font f,int cx,int cy,int radius,int score,float progress) {
        int color=score<25?Cozy.RED:score<50?Cozy.GOLD:score<75?Cozy.GREEN:Cozy.TEAL_HI;
        int n=radius<15?32:100;
        int half=radius<15?1:2;
        for(int i=0;i<n;i++) {
            double angle=i*2*Math.PI/n;
            int x=cx+(int)Math.round(Math.sin(angle)*radius);
            int y=cy-(int)Math.round(Math.cos(angle)*radius);
            g.fill(x-half,y-half,x+half+1,y+half+1,i<Math.round(score*progress*n/100f)?color:Cozy.CREAM_LO);
        }
        Cozy.center(g,f,""+score,cx,cy-4,Cozy.TEXT);
    }

    static String points(int quarters) {
        int a=Math.abs(quarters);
        return (quarters>0?"+":quarters<0?"-":"")+(a/4)+switch(a%4) {
            case 1 -> ".25"; case 2 -> ".5"; case 3 -> ".75"; default -> "";
        };
    }
    static String goal(int score,int stars) {
        return stars==5?"Keep 95 to hold five stars":(stars*25-score)+" points to star "+(stars+1);
    }
    private static String clip(Font f,String s,int w) {
        return f.width(s)<=w?s:f.plainSubstrByWidth(s,Math.max(0,w-f.width("...")))+"...";
    }
    static void draw(GuiGraphics g,Font f,int x,int y,CompoundTag page,float progress,int mx,int my) {
        var t=page.getCompound("Service");
        int score=t.getInt("Score");
        Cozy.card(g,x+10,y+37,91,126);
        Cozy.center(g,f,"Reputation",x+55,y+49,Cozy.TEAL);
        ring(g,f,x+55,y+91,25,score,progress);
        for(int i=0;i<4;i++)
            g.fill(x+44+i*6,y+100,x+48+i*6,y+103,i<t.getInt("Credit")?Cozy.GOLD:Cozy.CREAM_LO);
        int sum=0;
        for(var reason:Reason.values()) sum+=t.getInt(reason.name());
        Cozy.round(g,x+17,y+125,77,28,Cozy.CREAM_LO);
        Cozy.center(g,f,"Day change",x+55,y+129,Cozy.TEXT_SOFT);
        Cozy.center(g,f,points(sum),x+55,y+141,sum<0?Cozy.RED_LO:Cozy.TEAL);

        int good=t.getInt("Happy"),ok=t.getInt("Neutral"),bad=t.getInt("Unhappy");
        long total=(long)good+ok+bad;
        String rate=total==0?"No visits":Math.round(100.0*good/total)+"% happy";
        Cozy.card(g,x+106,y+37,184,126);
        Cozy.text(g,f,"Satisfaction",x+113,y+48,Cozy.TEAL);
        Cozy.text(g,f,rate,x+282-f.width(rate),y+48,Cozy.TEAL);
        int a=total==0?0:(int)(169L*good/total),b=total==0?0:(int)(169L*(good+ok)/total);
        g.fill(x+113,y+60,x+282,y+64,total==0?Cozy.CREAM_LO:Cozy.RED);
        g.fill(x+113,y+60,x+113+b,y+64,Cozy.GOLD);
        g.fill(x+113,y+60,x+113+a,y+64,Cozy.GREEN);
        Cozy.text(g,f,clip(f,"Happy "+good,55),x+113,y+68,Cozy.GREEN_LO);
        Cozy.center(g,f,clip(f,"Okay "+ok,53),x+198,y+68,Cozy.TEXT_SOFT);
        String upset=clip(f,"Upset "+bad,55);
        Cozy.text(g,f,upset,x+282-f.width(upset),y+68,Cozy.RED_LO);
        g.fill(x+113,y+80,x+282,y+81,Cozy.CREAM_LO);
        g.fill(x+197,y+85,x+198,y+157,Cozy.CREAM_LO);
        for(var reason:Reason.values()) {
            int i=reason.ordinal();
            int left=x+113+i/6*89, top=y+85+i%6*12;
            int value=t.getInt(reason.name());
            String label=points(value);
            int w=f.width(label);
            Cozy.text(g,f,clip(f,reason.label,77-w),left,top,Cozy.TEXT);
            Cozy.text(g,f,label,left+80-w,top,value<0?Cozy.RED_LO:value>0?Cozy.TEAL:Cozy.TEXT_SOFT);
        }
        String note=t.getBoolean("Partial")?"Tracking began partway through this day":
            page.getBoolean("Interrupted")?"Interrupted day • Recorded visits only":
            bad>0?"Hover over a row for service tips":"Happy visits include delighted customers";
        Cozy.round(g,x+10,y+168,280,20,Cozy.CREAM_LO);
        String hint=tip(mx-x,my-y,page);
        Cozy.center(g,f,clip(f,hint==null?note:hint,270),x+150,y+174,Cozy.TEAL);
    }
    private static String tip(int mx,int my,CompoundTag page) {
        var t=page.getCompound("Service");
        if(mx>=10 && mx<101 && my>=37 && my<163)
            return goal(t.getInt("Score"),page.getInt("Stars"))+"  •  "+t.getInt("Credit")+" of 4 quarters";
        if(mx<111 || mx>284 || my<84 || my>=156) return null;
        var reason=Reason.values()[(mx>=198?6:0)+(my-84)/12];
        return switch(reason) {
            case SALES -> "Serve shoppers before patience runs low";
            case MEALS -> "Serve a satisfying meal";
            case SPEED -> "Serve a satisfying meal in under 30 seconds";
            case FAVORITE -> "Match a diner's personal taste";
            case CRAVING -> "Sell today's craving for bonus points";
            case CHANGE -> "Return exact change within 12s for a bonus";
            case CARE -> "Staff perks and flowers for the florist";
            case ERRORS -> "Too much costs 1, too little costs 4";
            case QUEUE -> "Serve lines and tables before guests leave";
            case STOCK -> "Offer affordable goods and dishes";
            case CRITIC -> "Serve a premium dish in under 40 seconds";
            case WAGES -> "Leave enough in the till for payroll";
        };
    }
}
