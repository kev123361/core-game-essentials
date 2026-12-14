package com.longdudegames.platform.gdx.ui.widget;

import com.longdudegames.platform.core.settings.Resolution;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import com.longdudegames.platform.gdx.ui.focus.FocusScope;
import java.util.List;
import java.util.function.Consumer;

/** Specialized {@link ChoiceRow} for selecting a monitor {@link Resolution}. */
public final class ResolutionPicker extends ChoiceRow<Resolution> {

  public ResolutionPicker(
      String labelText,
      List<Resolution> resolutions,
      Resolution initialValue,
      PlatformSkin skin,
      FocusScope scope,
      InputService input,
      Consumer<Resolution> onChange) {
    super(labelText, resolutions, initialValue, Resolution::toString, skin, scope, input, onChange);
  }
}
