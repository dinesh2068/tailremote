package org.grimmoir.tailremote;
import android.view.*;

final class Touch implements View.OnTouchListener, View.OnGenericMotionListener {
    final Session q;
    double x,y;
    float sx,sy;
    boolean drag,scroll,secondary;
    long start;
    Touch(Session session){q=session;}
    void click(int op,int button){q.send(q.wire.pointer(op,button,x,y));}
    public boolean onGenericMotion(View v,MotionEvent e){
        if(!q.first || q.width==0 || q.height==0 || !e.isFromSource(InputDevice.SOURCE_MOUSE))return false;
        float k=Math.min(v.getWidth()/(float)q.width,v.getHeight()/(float)q.height);
        double mx=.5+(e.getX()-v.getWidth()*.5)/(k*q.width),my=.5+(e.getY()-v.getHeight()*.5)/(k*q.height);
        if(e.getActionMasked()==MotionEvent.ACTION_HOVER_MOVE)q.send(q.wire.pointer(1,0,mx,my));
        else if(e.getActionMasked()==MotionEvent.ACTION_SCROLL)
            q.send(Wire.wheel(mx,my,60*e.getAxisValue(MotionEvent.AXIS_HSCROLL),-60*e.getAxisValue(MotionEvent.AXIS_VSCROLL)));
        else return false;
        return true;
    }
    public boolean onTouch(View v,MotionEvent e){
        if(!q.first||q.width==0||q.height==0)return true;
        float k=Math.min(v.getWidth()/(float)q.width,v.getHeight()/(float)q.height);
        double nx=.5+(e.getX()-v.getWidth()*.5)/(k*q.width),ny=.5+(e.getY()-v.getHeight()*.5)/(k*q.height);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                secondary=e.isButtonPressed(MotionEvent.BUTTON_SECONDARY);scroll=drag=false;sx=e.getX();sy=e.getY();x=nx;y=ny;start=e.getEventTime();break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if(drag){click(3,0);drag=false;}scroll=true;sx=e.getX();sy=e.getY();break;
            case MotionEvent.ACTION_MOVE:
                if(scroll){
                    if(e.getPointerCount()>=2)q.send(Wire.wheel(x,y,sx-e.getX(),sy-e.getY()));
                    sx=e.getX();sy=e.getY();
                }else{
                    if(!drag&&Math.hypot(e.getX()-sx,e.getY()-sy)>ViewConfiguration.get(v.getContext()).getScaledTouchSlop()){
                        click(2,0);drag=true;
                    }
                    if(drag){x=nx;y=ny;click(1,0);}
                }break;
            case MotionEvent.ACTION_UP:
                if(!scroll){
                    int btn=!drag&&(e.getEventTime()-start>=500||secondary)?2:0;
                    if(!drag)click(2,btn);
                    x=nx;y=ny;click(3,btn);drag=false;
                }break;
            case MotionEvent.ACTION_CANCEL:if(drag)click(3,0);drag=false;break;
        }
        return true;
    }
}
