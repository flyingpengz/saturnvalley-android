package org.libsdl.app;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.*;
import android.widget.RelativeLayout;
import static android.text.InputType.*;

/** SDL's hidden text field, which the menu's fields type through. The keyboard
 *  must not suggest or learn what goes in: it can be a password. */
public final class PrivateText extends DummyEdit {
    private PrivateText(Context context) { super(context); }

    /** After SDLActivity.onCreate and before the first field. */
    public static void install(Context context) {
        SDLActivity.mTextEdit = new PrivateText(context);
        SDLActivity.mTextEdit.setVisibility(View.GONE);
        SDLActivity.mLayout.addView(SDLActivity.mTextEdit, new RelativeLayout.LayoutParams(1, 1));
    }
    @Override public InputConnection onCreateInputConnection(EditorInfo info) {
        InputConnection made = super.onCreateInputConnection(info);
        info.inputType = TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        info.imeOptions |= EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        return made;
    }
}
