package kumars.nilesh.callrecorder;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class ViewPagerAdapter extends FragmentStateAdapter {

    private HomeFragment homeFragment;
    private RecordingsFragment recordingsFragment;

    public ViewPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == 0) {
            homeFragment = new HomeFragment();
            return homeFragment;
        } else {
            recordingsFragment = new RecordingsFragment();
            return recordingsFragment;
        }
    }

    @Override
    public int getItemCount() {
        return 2;
    }

    public HomeFragment getHomeFragment() {
        return homeFragment;
    }

    public RecordingsFragment getRecordingsFragment() {
        return recordingsFragment;
    }
}
