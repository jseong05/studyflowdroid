package com.mlm.studymngr.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.mlm.studymngr.R;
import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.service.StudyTimerService;
import com.mlm.studymngr.sync.FirebaseSyncManager;
import com.mlm.studymngr.util.XmlBackupManager;

import java.io.InputStream;
import java.io.OutputStream;

public class SettingsFragment extends Fragment {

    private StudyDao dao;
    private TextView tvAuthStatus;

    private final ActivityResultLauncher<Intent> googleSignInLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                try {
                    GoogleSignInAccount account = task.getResult(ApiException.class);
                    AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
                    FirebaseAuth.getInstance().signInWithCredential(credential)
                        .addOnSuccessListener(authResult -> {
                            updateAuthStatus();
                            FirebaseSyncManager.startRealtimeListener(requireContext(), dao, null);
                            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshSyncBadge();
                            Toast.makeText(requireContext(), "Google 로그인 & 실시간 동기화 시작!", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> Toast.makeText(requireContext(), "Firebase 인증 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
                } catch (ApiException e) {
                    Toast.makeText(requireContext(), "Google 로그인 실패: " + e.getStatusCode(), Toast.LENGTH_SHORT).show();
                }
            }
        });

    private final ActivityResultLauncher<String> exportXmlLauncher =
        registerForActivityResult(new ActivityResultContracts.CreateDocument("application/xml"), uri -> {
            if (uri == null) return;
            try (OutputStream out = requireContext().getContentResolver().openOutputStream(uri)) {
                XmlBackupManager.exportToStream(dao, out);
                Toast.makeText(requireContext(), "XML 백업 저장 완료!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(requireContext(), "XML 저장 오류: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

    private final ActivityResultLauncher<String[]> importXmlLauncher =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) return;
            try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
                int count = XmlBackupManager.importFromStream(dao, in);
                FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                Toast.makeText(requireContext(), "XML 불러오기 완료 (" + count + "개 시간표)", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(requireContext(), "XML 불러오기 오류: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dao = AppDatabase.getInstance(requireContext()).studyDao();
        tvAuthStatus = view.findViewById(R.id.tv_auth_status);
        updateAuthStatus();

        SharedPreferences prefs = requireContext().getSharedPreferences("studymngr_prefs", Context.MODE_PRIVATE);

        view.findViewById(R.id.btn_theme_dark).setOnClickListener(v -> setThemeMode(AppCompatDelegate.MODE_NIGHT_YES));
        view.findViewById(R.id.btn_theme_light).setOnClickListener(v -> setThemeMode(AppCompatDelegate.MODE_NIGHT_NO));
        view.findViewById(R.id.btn_theme_auto).setOnClickListener(v -> setThemeMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));

        MaterialSwitch switchSound = view.findViewById(R.id.switch_sound);
        MaterialSwitch switchVibration = view.findViewById(R.id.switch_vibration);
        switchSound.setChecked(prefs.getBoolean("sound_enabled", true));
        switchVibration.setChecked(prefs.getBoolean("vibration_enabled", true));
        switchSound.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("sound_enabled", checked).apply());
        switchVibration.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("vibration_enabled", checked).apply());

        view.findViewById(R.id.btn_google_signin).setOnClickListener(v -> startGoogleSignIn());

        view.findViewById(R.id.btn_google_signout).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
            .setTitle("로그아웃")
            .setMessage("Google 계정에서 로그아웃하고 로컬 Room 모드로 전환할까요? (기기 내 데이터는 유지됩니다)")
            .setPositiveButton("로그아웃", (d, w) -> {
                FirebaseSyncManager.stopRealtimeListener();
                if (FirebaseSyncManager.isFirebaseConfigured(requireContext())) {
                    FirebaseAuth.getInstance().signOut();
                }
                updateAuthStatus();
                if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshSyncBadge();
                Toast.makeText(requireContext(), "로그아웃되었습니다.", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("취소", null)
            .show());

        view.findViewById(R.id.btn_delete_account).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
            .setTitle("계정 탈퇴 확인")
            .setMessage("정말 계정을 탈퇴하시겠습니까? Firebase 클라우드 백업 데이터가 삭제되며 복구할 수 없습니다.")
            .setPositiveButton("계정 탈퇴", (d, w) -> FirebaseSyncManager.deleteAccountAndCloudData(requireContext(), new FirebaseSyncManager.SyncCallback() {
                @Override public void onSuccess(String msg) {
                    updateAuthStatus();
                    if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshSyncBadge();
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                }
                @Override public void onError(String msg) { Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show(); }
            }))
            .setNegativeButton("취소", null)
            .show());

        view.findViewById(R.id.btn_cloud_backup).setOnClickListener(v ->
            FirebaseSyncManager.backupToFirestore(requireContext(), dao, new FirebaseSyncManager.SyncCallback() {
                @Override public void onSuccess(String msg) { Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show(); }
                @Override public void onError(String msg) { Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show(); }
            }));

        view.findViewById(R.id.btn_cloud_restore).setOnClickListener(v ->
            FirebaseSyncManager.restoreFromFirestore(requireContext(), dao, new FirebaseSyncManager.SyncCallback() {
                @Override public void onSuccess(String msg) { Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show(); }
                @Override public void onError(String msg) { Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show(); }
            }));

        view.findViewById(R.id.btn_xml_export).setOnClickListener(v ->
            exportXmlLauncher.launch("studyflow-backup-android.xml"));

        view.findViewById(R.id.btn_xml_import).setOnClickListener(v ->
            importXmlLauncher.launch(new String[]{"text/xml", "application/xml", "*/*"}));

        view.findViewById(R.id.btn_reset_all_data).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
            .setTitle("로컬 데이터 초기화")
            .setMessage("시간표, 타임어택 기록, 과목, 레벨 데이터를 모두 초기화할까요? (되돌릴 수 없습니다)")
            .setPositiveButton("모두 초기화", (d, w) -> {
                StudyTimerService.activeStopwatchIds.clear();
                StudyTimerService.taRunning = false;
                dao.clearTimetables();
                dao.clearTimeAttacks();
                dao.clearSubjects();
                dao.saveGameState(new GameStateEntity());
                FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                Toast.makeText(requireContext(), "모든 로컬 데이터가 초기화되었습니다.", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("취소", null)
            .show());
    }

    private void setThemeMode(int mode) {
        requireContext().getSharedPreferences("studymngr_prefs", Context.MODE_PRIVATE)
            .edit().putInt("night_mode", mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    private void startGoogleSignIn() {
        if (!FirebaseSyncManager.isFirebaseConfigured(requireContext())) {
            Toast.makeText(requireContext(), "app/google-services.json 파일을 추가한 뒤 다시 빌드해 주세요.", Toast.LENGTH_LONG).show();
            return;
        }
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build();
        GoogleSignInClient client = GoogleSignIn.getClient(requireContext(), gso);
        googleSignInLauncher.launch(client.getSignInIntent());
    }

    private void updateAuthStatus() {
        if (!FirebaseSyncManager.isFirebaseConfigured(requireContext())) {
            tvAuthStatus.setText("로컬 오프라인 모드 (Firebase 사용 시 app/google-services.json 추가 필요)");
            return;
        }
        FirebaseUser user = FirebaseSyncManager.getCurrentUser(requireContext());
        if (user == null) {
            tvAuthStatus.setText("로그인 없이 로컬 Room DB로 사용 중 (원할 때 로그인 가능)");
        } else {
            tvAuthStatus.setText("실시간 동기화 연결됨: " + (user.getEmail() != null ? user.getEmail() : user.getUid()));
        }
    }
}
