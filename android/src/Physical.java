package org.grimmoir.tailremote;
import android.view.KeyEvent;

final class Physical {
    static String code(int c){
        if(c>=KeyEvent.KEYCODE_A && c<=KeyEvent.KEYCODE_Z)return "Key"+(char)('A'+c-KeyEvent.KEYCODE_A);
        if(c>=KeyEvent.KEYCODE_0 && c<=KeyEvent.KEYCODE_9)return "Digit"+(c-KeyEvent.KEYCODE_0);
        if(c>=KeyEvent.KEYCODE_F1&&c<=KeyEvent.KEYCODE_F12)return "F"+(c-KeyEvent.KEYCODE_F1+1);
        switch(c){
            case KeyEvent.KEYCODE_SPACE:return "Space";
            case KeyEvent.KEYCODE_ENTER:return "Enter";
            case KeyEvent.KEYCODE_DEL:return "Backspace";
            case KeyEvent.KEYCODE_FORWARD_DEL:return "Delete";
            case KeyEvent.KEYCODE_ESCAPE:return "Escape";
            case KeyEvent.KEYCODE_TAB:return "Tab";
            case KeyEvent.KEYCODE_DPAD_LEFT:return "ArrowLeft";
            case KeyEvent.KEYCODE_DPAD_RIGHT:return "ArrowRight";
            case KeyEvent.KEYCODE_DPAD_UP:return "ArrowUp";
            case KeyEvent.KEYCODE_DPAD_DOWN:return "ArrowDown";
            case KeyEvent.KEYCODE_SHIFT_LEFT:return "ShiftLeft";
            case KeyEvent.KEYCODE_SHIFT_RIGHT:return "ShiftRight";
            case KeyEvent.KEYCODE_CTRL_LEFT:return "ControlLeft";
            case KeyEvent.KEYCODE_CTRL_RIGHT:return "ControlRight";
            case KeyEvent.KEYCODE_META_LEFT:return "MetaLeft";
            case KeyEvent.KEYCODE_META_RIGHT:return "MetaRight";
            case KeyEvent.KEYCODE_ALT_LEFT:return "AltLeft";
            case KeyEvent.KEYCODE_ALT_RIGHT:return "AltRight";
            case KeyEvent.KEYCODE_MINUS:return "Minus";
            case KeyEvent.KEYCODE_EQUALS:return "Equal";
            case KeyEvent.KEYCODE_SEMICOLON:return "Semicolon";
            case KeyEvent.KEYCODE_COMMA:return "Comma";
            case KeyEvent.KEYCODE_PERIOD:return "Period";
            case KeyEvent.KEYCODE_SLASH:return "Slash";
            case KeyEvent.KEYCODE_BACKSLASH:return "Backslash";
            case KeyEvent.KEYCODE_APOSTROPHE:return "Quote";
            case KeyEvent.KEYCODE_GRAVE:return "Backquote";
            case KeyEvent.KEYCODE_LEFT_BRACKET:return "BracketLeft";
            case KeyEvent.KEYCODE_RIGHT_BRACKET:return "BracketRight";
            case KeyEvent.KEYCODE_PAGE_UP:return "PageUp";
            case KeyEvent.KEYCODE_PAGE_DOWN:return "PageDown";
            case KeyEvent.KEYCODE_MOVE_HOME:return "Home";
            case KeyEvent.KEYCODE_MOVE_END:return "End";
            default:return null;
        }
    }
}
