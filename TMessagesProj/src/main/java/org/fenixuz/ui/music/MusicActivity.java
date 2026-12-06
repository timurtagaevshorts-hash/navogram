package org.fenixuz.ui.music;

import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;

import org.fenixuz.music.LocalMusic;
import org.fenixuz.utils.LanguageCode;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SizeNotifierFrameLayout;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.Cells.SharedAudioCell;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.MainTabsActivity;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;

/** The music tab: local tracks of the phone, played through the shared MediaController. */
public class MusicActivity extends BaseFragment implements MainTabsActivity.TabFragmentDelegate {

    private static final int MENU_SHUFFLE = 100;
    private static final int MENU_REPEAT = 101;
    private static final int MENU_RESCAN = 102;

    private boolean hasMainTabs;
    private int additionNavigationBarHeight;

    private SizeNotifierFrameLayout contentView;
    private UniversalRecyclerView listView;
    private LinearLayoutManager layoutManager;
    private TextView emptyView;
    private MusicPlayerBar playerBar;
    private SimpleActionBarMenuItem shuffleItem, repeatItem;

    public MusicActivity(Bundle args) {
        super(args);
        if (args != null) {
            hasMainTabs = args.getBoolean("hasMainTabs", false);
        }
        additionNavigationBarHeight = hasMainTabs ? AndroidUtilities.dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS) : 0;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setTitle(LanguageCode.INSTANCE.getMyTitles(579));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == MENU_SHUFFLE) {
                    toggleShuffle();
                } else if (id == MENU_REPEAT) {
                    toggleRepeat();
                } else if (id == MENU_RESCAN) {
                    rescan(true);
                }
            }
        });

        contentView = new SizeNotifierFrameLayout(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                checkUi_padding();
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        fragmentView = contentView;

        listView = new UniversalRecyclerView(this, this::fillItems, this::onItemClick, null);
        listView.adapter.setApplyBackground(false);
        listView.setClipToPadding(false);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.TOP));

        emptyView = new TextView(context);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(AndroidUtilities.dp(28), 0, AndroidUtilities.dp(28), 0);
        emptyView.setOnClickListener(v -> {
            if (!LocalMusic.hasPermission()) {
                LocalMusic.requestPermission(getParentActivity());
            } else {
                rescan(true);
            }
        });
        contentView.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setEmptyView(emptyView);

        playerBar = new MusicPlayerBar(context, getCurrentAccount());
        playerBar.setDelegate(() -> {
            MediaController.getInstance().cleanupPlayer(true, true);
            playerBar.bind();
        });
        FrameLayout.LayoutParams barLp = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM);
        barLp.leftMargin = barLp.rightMargin = AndroidUtilities.dp(12);
        contentView.addView(playerBar, barLp);

        SimpleActionBarMenu menu = simpleActionBar.createMenu();
        shuffleItem = menu.addItem(MENU_SHUFFLE, SharedConfig.shuffleMusic ? R.drawable.player_new_shuffle : R.drawable.player_new_shuffle_off);
        shuffleItem.setContentDescription(LanguageCode.INSTANCE.getMyTitles(588));
        repeatItem = menu.addItem(MENU_REPEAT, SharedConfig.repeatMode == 0 ? R.drawable.player_new_repeat_off : R.drawable.player_new_repeatall);
        repeatItem.setContentDescription(LanguageCode.INSTANCE.getMyTitles(589));
        menu.addItem(MENU_RESCAN, R.drawable.fenix_music_refresh).setContentDescription(LanguageCode.INSTANCE.getMyTitles(587));

        updateEmptyView();
        return contentView;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asSpace(-100, AndroidUtilities.dp(1)));
        adapter.whiteSectionStart();
        ArrayList<MediaController.AudioEntry> songs = LocalMusic.songs;
        for (int i = 0; i < songs.size(); i++) {
            items.add(SharedAudioCell.Factory.as(songs.get(i), this::needPlayMessage));
        }
        adapter.whiteSectionEnd();
    }

    private void onItemClick(UItem item, View view, Integer position, Float x, Float y) {
        if (item != null && item.object instanceof MediaController.AudioEntry) {
            MessageObject messageObject = ((MediaController.AudioEntry) item.object).messageObject;
            if (messageObject != null) {
                needPlayMessage(messageObject);
                if (view instanceof SharedAudioCell) {
                    ((SharedAudioCell) view).updateButtonState(false, true);
                }
            }
        }
    }

    private Boolean needPlayMessage(MessageObject messageObject) {
        ArrayList<MessageObject> playlist = new ArrayList<>();
        ArrayList<MediaController.AudioEntry> songs = LocalMusic.songs;
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).messageObject != null) {
                playlist.add(songs.get(i).messageObject);
            }
        }
        if (playlist.isEmpty()) {
            playlist.add(messageObject);
        }
        return MediaController.getInstance().setPlaylist(playlist, messageObject, 0, false, null, 0);
    }

    private void toggleShuffle() {
        boolean enable = !SharedConfig.shuffleMusic;
        SharedConfig.setPlaybackOrderType(enable ? 2 : 0);
        toast(LanguageCode.INSTANCE.getMyTitles(enable ? 583 : 584));
        if (shuffleItem != null) {
            shuffleItem.setIcon(enable ? R.drawable.player_new_shuffle : R.drawable.player_new_shuffle_off);
        }
    }

    private void toggleRepeat() {
        boolean enable = SharedConfig.repeatMode == 0;
        SharedConfig.setRepeatMode(enable ? 1 : 0);
        toast(LanguageCode.INSTANCE.getMyTitles(enable ? 585 : 586));
        if (repeatItem != null) {
            repeatItem.setIcon(enable ? R.drawable.player_new_repeatall : R.drawable.player_new_repeat_off);
        }
    }

    private void toast(String text) {
        if (getContext() != null) {
            Toast.makeText(getContext(), text, Toast.LENGTH_SHORT).show();
        }
    }

    private void rescan(boolean forced) {
        if (!LocalMusic.hasPermission()) {
            if (forced) {
                LocalMusic.requestPermission(getParentActivity());
            }
            updateEmptyView();
            return;
        }
        if (LocalMusic.isScanning() || LocalMusic.isLoaded() && !forced) {
            return;
        }
        updateEmptyView();
        LocalMusic.scan(getCurrentAccount(), param -> {
            if (listView != null) {
                listView.adapter.update(true);
            }
            updateEmptyView();
            checkUi_padding();
        });
    }

    private void updateEmptyView() {
        if (emptyView == null) {
            return;
        }
        int title;
        if (!LocalMusic.hasPermission()) {
            title = 581;
        } else if (!LocalMusic.isLoaded()) {
            title = 582;
        } else if (LocalMusic.songs.isEmpty()) {
            title = 580;
        } else {
            title = 0;
        }
        emptyView.setText(title == 0 ? "" : LanguageCode.INSTANCE.getMyTitles(title));
        emptyView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
    }

    private void checkUi_padding() {
        if (listView == null) {
            return;
        }
        int bottom = additionNavigationBarHeight;
        if (playerBar != null && playerBar.getVisibility() == View.VISIBLE) {
            int height = playerBar.getMeasuredHeight();
            bottom += (height > 0 ? height : AndroidUtilities.dp(84)) + AndroidUtilities.dp(6);
        }
        BaseFragmentSimpleGlass.setListViewParams(listView, mSystemInsets.top, mSystemInsets.bottom,
            ActionBar.getCurrentActionBarHeight(), bottom);
        if (playerBar != null) {
            playerBar.setBottomMargin(mSystemInsets.bottom + additionNavigationBarHeight);
        }
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        checkUi_padding();
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void onResume() {
        super.onResume();
        rescan(false);
        if (playerBar != null) {
            playerBar.bind();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (playerBar != null) {
            playerBar.bind();
        }
    }

    @Override
    public void onParentScrollToTop() {
        if (layoutManager != null && listView != null) {
            layoutManager.smoothScrollToPosition(listView, null, 0);
        }
    }

    @Override
    public boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
        return true;
    }
}
