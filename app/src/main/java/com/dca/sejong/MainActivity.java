package com.dca.sejong;

import android.Manifest;
import android.app.DownloadManager;
import android.app.IntentService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;
import android.widget.ExpandableListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.dca.sejong.common.utils.GattAttributes;
import com.dca.sejong.R;
import com.dca.sejong.common.AppPreference;
import com.dca.sejong.common.Define;
import com.dca.sejong.common.utils.Logs;
import com.dca.sejong.common.utils.PermissionUtils;
import com.dca.sejong.splash.SplashActivity;
import com.dca.sejong.web.BaseWebChromeClient;
import com.dca.sejong.web.BaseWebClient;
import com.dca.sejong.web.BaseWebView;
import com.dca.sejong.web.JavaScriptBridge;
import com.dca.sejong.web.JavaScriptCmd;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;


public class MainActivity extends BaseActivity {
    private static final String TAG = MainActivity.class.getSimpleName();

    private FrameLayout mWebViewContainer;
    private String mCurrentWebPage;
    private JavaScriptBridge mJsBridge;
    private ImageView ivCapture;
    private MainActivity mActivity;
    private DownloadManager mDownloadManager;
    private Long mDownloadQueueId;
    private Context mContext;
    private BaseWebView webView;
    private BaseWebChromeClient chromeClient;
    private File file =null;
    public final static int FILECHOOSER_NORMAL_REQ_CODE = 2001;
    public final static int FILECHOOSER_LOLLIPOP_REQ_CODE = 2002;
    private String mCurrentPhotoPath;
    private Uri cameraImageUri = null;
    private Handler mHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Logs.e("[onCreate]");
        mContext = this;
        mActivity = this;
        mHandler = new Handler();
        mWebViewContainer = findViewById(R.id.webview_container);
        webView = (BaseWebView) mWebViewContainer.getChildAt(mWebViewContainer.getChildCount() - 1);
        webView.setTag(1);

        BaseWebClient client = new BaseWebClient(this, mWebViewContainer);
        webView.setWebViewClient(client);

        mJsBridge = new JavaScriptBridge(this, mWebViewContainer);
        webView.addJavascriptInterface(mJsBridge, JavaScriptBridge.CALL_NAME);

        chromeClient = new BaseWebChromeClient(this, mWebViewContainer, mJsBridge);
        webView.setWebChromeClient(chromeClient);

        webView.clearHistory();
        webView.clearCache(true);
        getOnBackPressedDispatcher().addCallback(this, callback);
        showProgressDialog();
        loadWebview();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Logs.e("[onNewIntent]");
        //Bundle extras = intent.getExtras();
        Intent extras = getIntent();
        if(extras != null) {
            AppApplication.pushLinkUrl = extras.getStringExtra("link");
            Logs.e("[onNewIntent] pushLinkUrl : " + AppApplication.pushLinkUrl);
            Logs.e("extras : " + extras);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        AppApplication.setCurrentActivity(this);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_200);
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_201);
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_202);
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_203);
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_301);
        filter.addAction(Define.ACTION_JAVASCRIPT_CMD_303);
        //registerReceiver(mBroadcastReceiver, filter);
        // Download 로직 생성시 추가해야함 나중에
        /*registerReceiver(downloadCompleteReceiver,
                new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));*/
    }

    @Override
    protected void onPause() {
        super.onPause();

        //unregisterReceiver(mBroadcastReceiver);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    OnBackPressedCallback callback = new OnBackPressedCallback(true) {
        @Override
        public void handleOnBackPressed() {
            Logs.e("onBackPressed : " + mCurrentWebPage);
            if (TextUtils.isEmpty(mCurrentWebPage)) {
                finish();
            } else {
                int webViewCnt = mWebViewContainer.getChildCount();
                if (webViewCnt > 1) {
                    mWebViewContainer.removeViewAt(webViewCnt - 1);
                } else {
                    if (webView.canGoBack())
                        webView.goBack();
                    else {
                        webView.clearCache(true);
                        webView.clearHistory();
                        mJsBridge.callJavascriptFunc("appBackButton", null);
                    }
                }
            }
        }
    };
  /*  @Override
    public void onBackPressed() {
        super.onBackPressed();
        Logs.e("onBackPressed : " + mCurrentWebPage);
        if (TextUtils.isEmpty(mCurrentWebPage)) {
            finish();
        } else {
            int webViewCnt = mWebViewContainer.getChildCount();
            if (webViewCnt > 1) {
                mWebViewContainer.removeViewAt(webViewCnt - 1);
            } else {
                if (webView.canGoBack())
                    webView.goBack();
                else {
                    webView.clearCache(true);
                    webView.clearHistory();
                    mJsBridge.callJavascriptFunc("appBackButton", null);
                }
            }
        }
    }*/

    /**
     * POST방식일 경우 주석을 풀어서 확인한다.
     * Intent로 받은 Url을 로드한다.
     */
    public void loadWebview(){
        Intent intent = getIntent();
        String url = intent.getStringExtra("url");
        Logs.e("MainActivity - url : " + url);
        //Test용
        url = url+"sample.do";
        String param = "";
        if (intent.hasExtra("param"))
            param = intent.getStringExtra("param");

        showProgressDialog();

        /*if (TextUtils.isEmpty(param)) {
            webView.loadUrl(url);
        }
        else {
            Logs.e("MainActivity - param : " + param);
            webView.postUrl(url, param.getBytes());
        }*/

        /*Map<String, String> headers = new HashMap<>();
        headers.put("Set-Cookie", "Secure;SameSite=None;");
        headers.put("Accept-Language", "ko-KR,ko");

        webView.loadUrl(url, headers);*/
        webView.loadUrl(url);
    }
    /**
     *
     * 현재 페이지 url을 저장한다.
     */
    public void setCurrentPage(String page){
        mCurrentWebPage = page;
    }
    /**
     * 자동로그인, 아이디저장의 정보를 JSON형태로 보내준다.
     */
    public void sendUserLoinInfo() {
        String uli = AppPreference.getUserLoginInfo();
        if(uli != null && !uli.equals(""))
            mJsBridge.callJavascriptFuncWithString("getUserLoginInfo", uli);
    }
    // JS 통신 로직
    private BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            Logs.e("[onReceive] action : " + action);
            switch(action) {
                case Define.ACTION_JAVASCRIPT_CMD_200:
                    if(ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        PermissionUtils.checkRuntimePermission(MainActivity.this, Define.gPermissionCameraList, Define.REQUEST_CAMERA_PERMISSION);
                    }
                    else {
                        //Camera 실행 로직
                    }
                    break;
                default:
                    break;
            }
        }
    };

}