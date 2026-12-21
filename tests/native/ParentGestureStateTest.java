package com.studyontv.tv;

public final class ParentGestureStateTest {
    private static int passed;
    private static void ok(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void test(String name, Runnable run) { run.run(); passed++; System.out.println("PASS " + name); }
    private static ParentGestureState armed() {
        ParentGestureState s = new ParentGestureState(8);
        s.key(0, 0, 0, 0); s.longPress(2000); s.key(1, 0, 0, 2010);
        return s;
    }
    public static void main(String[] args) {
        test("initial OK down is consumed and never selects", () -> {
            ParentGestureState.Result r = new ParentGestureState(8).key(0, 0, 0, 0);
            ok(r.flags == 1 && r.attempt == null, "initial down");
        });
        test("short OK selects exactly once on up", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);
            ok(s.key(1,0,0,100).flags == 3, "short click");
            ok(s.key(1,0,0,101).flags == 1, "duplicate up");
        });
        test("1999ms has no arm cue", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);
            ok(s.longPress(1999).flags == 0, "early cue");
        });
        test("2000ms arms and emits one cue, no select", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);
            ok(s.longPress(2000).flags == 5, "cue");
            ok(s.longPress(2001).flags == 0, "duplicate cue");
            ok(s.key(1,0,0,2100).flags == 1, "long up selected");
        });
        test("repeated OK events do not select or repeat cue", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);
            for (int i=1;i<10;i++) ok(s.key(0,0,i,i*100).flags==1, "repeat");
            ok(s.longPress(2000).flags==5, "arm"); ok(s.key(0,0,10,2050).flags==1, "repeat armed");
        });
        test("late timer still treats >=2s release as long", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);
            ok(s.key(1,0,0,2500).flags==5, "late up");
            ok(s.longPress(2501).flags==0, "second cue");
        });
        test("directions before long OK is released are ignored", () -> {
            ParentGestureState s = new ParentGestureState(8); s.key(0,0,0,0);s.longPress(2000);
            for(int i=0;i<8;i++) ok(s.key(0,1,0,2010+i).attempt==null, "premature direction");
            s.key(1,0,0,2050);
            for(int i=0;i<7;i++) ok(s.key(0,2,0,2100+i).attempt==null,"length");
            ok("22222222".equals(s.key(0,2,0,2200).attempt),"after release");
        });
        test("only complete fixed-length sequence becomes an attempt", () -> {
            ParentGestureState s=armed();
            for(int i=0;i<7;i++) ok(s.key(0,1,0,2100+i).attempt==null,"prefix oracle");
            ok("11111111".equals(s.key(0,1,0,2200).attempt),"full");
        });
        test("direction repeats and key ups are not extra strokes", () -> {
            ParentGestureState s=armed();
            s.key(0,1,0,2100);s.key(0,1,1,2110);s.key(1,1,0,2120);
            for(int i=0;i<6;i++)ok(s.key(0,2,0,2200+i).attempt==null,"repeat added");
            ok("12222222".equals(s.key(0,2,0,2300).attempt),"actual strokes");
        });
        test("input timeout consumes current event without an attempt", () -> {
            ParentGestureState s=armed(); ParentGestureState.Result r=s.key(0,1,0,14000);
            ok(r.flags==1 && r.attempt==null && !s.active(),"timeout");
        });
        test("reset during hold makes later release harmless", () -> {
            ParentGestureState s=new ParentGestureState(8);s.key(0,0,0,0);s.reset();
            ok(s.longPress(2000).flags==0,"canceled cue");
            ok(s.key(1,0,0,2100).flags==1,"canceled select");
        });
        test("reset after arm discards partial credential", () -> {
            ParentGestureState s=armed();s.key(0,1,0,2200);s.reset();
            ok(s.key(0,1,0,2300).flags==0,"still armed");
        });
        test("other key cancels armed sequence and is consumed", () -> {
            ParentGestureState s=armed();ok(s.key(0,5,0,2200).flags==1,"cancel consume");
            ok(!s.active(),"cancel state");
        });
        test("ordinary direction keys outside gesture pass through", () -> {
            ParentGestureState s=new ParentGestureState(8);
            ok(s.key(0,1,0,0).flags==0 && s.key(1,1,0,1).flags==0,"normal movement");
        });
        test("8 and 16 strokes supported; outside bounds rejected", () -> {
            new ParentGestureState(8);new ParentGestureState(16);
            for(int n:new int[]{0,7,17}) {
                boolean threw=false;try{new ParentGestureState(n);}catch(IllegalArgumentException ex){threw=true;}
                ok(threw,"bad length");
            }
        });
        test("completed attempt drains held repeats and release", () -> {
            ParentGestureState s=armed();
            for(int i=0;i<8;i++) s.key(0,1,0,2200+i);
            ok(s.key(0,1,1,2300).flags==1,"repeat leaked");
            ok(s.key(1,1,0,2400).flags==1,"up leaked");
            ok(s.key(0,1,0,2500).flags==0,"next ordinary press lost");
        });
        test("timer expiration drains currently held direction", () -> {
            ParentGestureState s=armed();s.key(0,1,0,2200);s.expire();
            ok(s.key(0,1,1,15000).flags==1,"expired repeat leaked");
            ok(s.key(1,1,0,15100).flags==1,"expired up leaked");
        });
        test("other key cancels hold without a later short select", () -> {
            ParentGestureState s=new ParentGestureState(8);s.key(0,0,0,0);
            ok(s.key(0,1,0,500).flags==0,"direction navigation");
            ok(s.key(1,0,0,600).flags==1,"canceled hold clicked");
        });
        test("first four failed attempts remain allowed", () -> {
            ParentGestureThrottle s=new ParentGestureThrottle(0,0);
            for(int i=1;i<=4;i++){s=s.failed(100);ok(s.failures==i && s.allowed(100),"fail "+i);}
        });
        test("fifth failure starts five-minute cooldown", () -> {
            ParentGestureThrottle s=new ParentGestureThrottle(4,0).failed(1000);
            ok(s.failures==0 && s.blockedUntil==301000 && !s.allowed(300999),"cooldown");
            ok(s.allowed(301000),"expiry");
        });
        test("reload persisted cooldown keeps guesses blocked", () -> {
            ParentGestureThrottle a=new ParentGestureThrottle(4,0).failed(1000);
            ParentGestureThrottle reload=new ParentGestureThrottle(a.failures,a.blockedUntil);
            ok(!reload.allowed(2000),"restart bypass");
            ok(reload.failed(2000).blockedUntil==301000,"blocked retry changed timer");
        });
        System.out.println(passed + "/21 native state/throttle behavior tests passed; no TV or player test.");
    }
}
