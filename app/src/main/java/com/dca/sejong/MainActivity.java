package com.dca.sejong;

import static com.doinglab.foodlens.sdk.NutritionRetrieveMode.TOP1_NUTRITION_ONLY;
import static com.doinglab.foodlens.sdk.ui.util.BitmapUtil.readContentIntoByteArray;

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
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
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
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.dca.sejong.common.utils.BitmapUtil;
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
import java.io.FileInputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.doinglab.foodlens.sdk.FoodLens;
import com.doinglab.foodlens.sdk.FoodLensBundle;
import com.doinglab.foodlens.sdk.NetworkService;
import com.doinglab.foodlens.sdk.NutritionResultHandler;
import com.doinglab.foodlens.sdk.RecognizeResultHandler;
import com.doinglab.foodlens.sdk.UIService;
import com.doinglab.foodlens.sdk.UIServiceMode;
import com.doinglab.foodlens.sdk.UIServiceResultHandler;
import com.doinglab.foodlens.sdk.errors.BaseError;
import com.doinglab.foodlens.sdk.network.model.NutritionResult;
import com.doinglab.foodlens.sdk.network.model.RecognitionResult;
import com.doinglab.foodlens.sdk.network.model.UserSelectedResult;
import com.doinglab.foodlens.sdk.theme.BottomWidgetTheme;
import com.doinglab.foodlens.sdk.theme.DefaultWidgetTheme;
import com.doinglab.foodlens.sdk.theme.ToolbarTheme;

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

    private UIService uiService;
    private String foodImagePath = "";
    final int REQ_PICTURE = 0x02;
    private NetworkService ns;
    private RecognitionResult recognitionResult;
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
        //FoodLens 초기화
        uiService = FoodLens.createUIService(this);
        BottomWidgetTheme bottomWidgetTheme =  new BottomWidgetTheme(this);
        bottomWidgetTheme.setButtonTextColor(Color.parseColor("#ffffff"));
        bottomWidgetTheme.setWidgetColor(Color.parseColor("#0A58CA"));

        DefaultWidgetTheme defaultWidgetTheme = new DefaultWidgetTheme(this);
        defaultWidgetTheme.setWidgetColor(Color.parseColor("#0A58CA"));
        defaultWidgetTheme.setButtonTextColor(Color.parseColor("#0A58CA"));

        ToolbarTheme toolbarTheme = new ToolbarTheme(this);
        toolbarTheme.setBackgroundColor(Color.parseColor("#0A58CA"));
        toolbarTheme.setWidgetColor(Color.parseColor("#0A58CA"));

        uiService.setBottomWidgetTheme(bottomWidgetTheme);
        uiService.setDefaultWidgetTheme(defaultWidgetTheme);
        uiService.setToolbarTheme(toolbarTheme);
        uiService.setUiServiceMode(UIServiceMode.USER_SELECTED_WITH_CANDIDATES);
        uiService.setUseActivityResult(false);
        try {
            FoodLensBundle bundle = new FoodLensBundle();
            bundle.setEnableManualInput(true);
            bundle.setSaveToGallery(true);
            bundle.setUseImageRecordDate(false);
            uiService.setDataBundle(bundle);
        } catch (Exception e) {

        }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            mContext.registerReceiver(mBroadcastReceiver, filter,Context.RECEIVER_EXPORTED);
        } else {
            mContext.registerReceiver(mBroadcastReceiver, filter);
        }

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
        url = url+"foodMain.do";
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
    public void startFoodLensCamera(){
        uiService.startFoodLensCamera(MainActivity.this, new UIServiceResultHandler() {
            @Override
            public void onSuccess(UserSelectedResult result) {
                mJsBridge.callJavascriptFuncWithString("returnFoodData", result.toJSONString());
            }
            @Override
            public void onCancel() {
                Log.d("MSG_LOG", "Recognition Cancel");
            }

            @Override
            public void onError(BaseError error) {
                Log.d("MSG_LOG", error.getMessage());
            }
        });
    }
    public void startFoodLensEdit(String json,String foodhisSeq){
        recognitionResult = RecognitionResult.create(json);
        uiService.startFoodLensDataEdit(MainActivity.this, recognitionResult, new UIServiceResultHandler() {
            @Override
            public void onSuccess(UserSelectedResult result) {
                JSONObject obj = new JSONObject();
                try {
                    obj.put("data",result.toJSONString());
                    obj.put("foodhisSeq",foodhisSeq);
                } catch (JSONException e) {
                    throw new RuntimeException(e);
                }
                mJsBridge.callJavascriptFunc("editFoodData", obj);
            }

            @Override
            public void onCancel() {
                Log.d("MSG_LOG", "Recognition Cancel");
            }

            @Override
            public void onError(BaseError error) {
                Log.d("MSG_LOG", error.getMessage());
            }
        });
    }
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Logs.e("혹시여기?");
        if (requestCode == REQ_PICTURE && resultCode == RESULT_OK && null != data) {
            Uri selectedImage = data.getData();
            String[] filePathColumn = { MediaStore.Images.Media.DATA };

            Cursor cursor = getContentResolver().query(selectedImage,
                    filePathColumn, null, null, null);
            cursor.moveToFirst();

            int columnIndex = cursor.getColumnIndex(filePathColumn[0]);
            String picturePath = cursor.getString(columnIndex);
            cursor.close();

            final byte[] byteData = readContentIntoByteArray(new File(picturePath));

            ns = FoodLens.createNetworkService(getApplicationContext());
            ns.setNutritionRetrieveMode(TOP1_NUTRITION_ONLY);
            ns.predictMultipleFood(byteData, new RecognizeResultHandler() {
                @Override
                public void onSuccess(RecognitionResult result) {

                    Logs.e("Result from Network Service");
                    Logs.e(result.toJSONString());

                }
                @Override
                public void onError(BaseError errorReason) {
                    Log.e("FOODLENS_LOG", errorReason.getMessage());

                }
            });
            ns.getNutritionInfo(20, new NutritionResultHandler() {
                @Override
                public void onSuccess(NutritionResult result) {

                }

                @Override
                public void onError(BaseError errorReason) {

                }
            });
        }
        Logs.e("This?");
        uiService.onActivityResult(requestCode, resultCode, data);
    }
    public void getBase64FromFile(String filePath,String index) throws JSONException {
        File file = new File(filePath);
        byte[] fileBytes = new byte[(int) file.length()];
        try {
            FileInputStream fis = new FileInputStream(file);
            fis.read(fileBytes);
            fis.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        JSONObject json = new JSONObject();
        json.put("data",Base64.encodeToString(fileBytes, Base64.DEFAULT));
        json.put("index",index);
        mJsBridge.callJavascriptFunc("foodImageCallBack",json);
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
                case Define.ACTION_JAVASCRIPT_CMD_201:
                    if(ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        Logs.e("201카메라 권한 체크");
                        PermissionUtils.checkRuntimePermission(MainActivity.this, Define.gPermissionCameraList, Define.REQUEST_CAMERA_PERMISSION);
                    }
                    else {
                        //Camera 실행 로직
                        Logs.e("푸드렌즈카메라실행");
                        startFoodLensCamera();
                    }
                    break;
                case Define.ACTION_JAVASCRIPT_CMD_202:
                    Logs.e("푸드렌즈에디터실행");
                    startFoodLensEdit(intent.getStringExtra("data"),intent.getStringExtra("foodhisSeq"));
                    break;
                case Define.ACTION_JAVASCRIPT_CMD_203:
                    Logs.e("푸드렌즈이미지전달");
                    try {
                        getBase64FromFile(intent.getStringExtra("imagePath"),intent.getStringExtra("index"));
                    } catch (JSONException e) {
                        throw new RuntimeException(e);
                    }
                    break;
                default:
                    break;
            }
        }
    };

}