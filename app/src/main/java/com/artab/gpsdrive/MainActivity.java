package com.artab.gpsdrive;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Looper;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.os.Handler;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private LocationManager lm;
    private TextView speed, status, weather, distance, altitude;
    private double maxSpeed=0, totalKm=0;
    private Location previous;
    private boolean weatherBusy=false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(8,12,24));
        getWindow().setNavigationBarColor(Color.rgb(8,12,24));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(24,36,24,24);
        root.setBackgroundColor(Color.rgb(8,12,24));
        setContentView(root);

        root.addView(make("GPS SPEEDOMETER", 20, Color.WHITE));
        speed = make("0", 104, Color.rgb(67,205,255));
        root.addView(speed);
        root.addView(make("km/h", 24, Color.LTGRAY));
        status = make("در انتظار دریافت GPS", 17, Color.YELLOW);
        root.addView(status);
        weather = make("دمای بیرون: در حال دریافت...", 20, Color.WHITE);
        root.addView(weather);
        distance = make("مسافت: 0.00 km    |    بیشینه: 0 km/h", 16, Color.LTGRAY);
        root.addView(distance);
        altitude = make("ارتفاع: -- m", 16, Color.LTGRAY);
        root.addView(altitude);
        root.addView(make("برای دریافت سرعت، موقعیت مکانی گوشی را روشن کنید.", 14, Color.GRAY));

        lm = (LocationManager)getSystemService(LOCATION_SERVICE);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 10);
        } else startGps();
    }

    private TextView make(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(4,12,4,12);
        return t;
    }

    private void startGps() {
        try {
            status.setText("GPS فعال؛ منتظر موقعیت...");
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, listener);
            } else status.setText("لطفاً GPS گوشی را روشن کنید");
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 0, listener);
            }
        } catch (SecurityException e) {
            status.setText("مجوز مکان داده نشده است");
        }
    }

    private final LocationListener listener = new LocationListener() {
        @Override public void onLocationChanged(Location loc) {
            double kmh = loc.hasSpeed() ? loc.getSpeed()*3.6 : 0;
            speed.setText(String.format(Locale.US,"%.0f",kmh));
            if (kmh > maxSpeed) maxSpeed=kmh;
            if (previous != null) {
                float d=previous.distanceTo(loc);
                if (d < 500) totalKm += d/1000.0;
            }
            previous = loc;
            distance.setText(String.format(Locale.US,
                "مسافت: %.2f km    |    بیشینه: %.0f km/h",totalKm,maxSpeed));
            altitude.setText(String.format(Locale.US,
                "ارتفاع: %.0f m",loc.hasAltitude()?loc.getAltitude():0));
            status.setText("GPS متصل");
            if (!weatherBusy) fetchWeather(loc.getLatitude(),loc.getLongitude());
        }
    };

    private void fetchWeather(double lat,double lon) {
        weatherBusy=true;
        new Thread(() -> {
            String result="دمای بیرون: نامشخص";
            try {
                URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude="+lat+
                    "&longitude="+lon+"&current=temperature_2m");
                HttpURLConnection c=(HttpURLConnection)url.openConnection();
                c.setConnectTimeout(7000);
                c.setReadTimeout(7000);
                java.io.InputStream in=c.getInputStream();
                java.util.Scanner sc=new java.util.Scanner(in).useDelimiter("\\A");
                String json=sc.hasNext()?sc.next():"{}";
                c.disconnect();
                JSONObject obj=new JSONObject(json).getJSONObject("current");
                result=String.format(Locale.US,"دمای بیرون: %.1f °C",
                    obj.getDouble("temperature_2m"));
            } catch(Exception ignored) {}
            final String r=result;
            runOnUiThread(() -> {
                weather.setText(r);
                weatherBusy=false;
            });
        }).start();
    }

    @Override public void onRequestPermissionsResult(int req,String[] p,int[] g) {
        super.onRequestPermissionsResult(req,p,g);
        if(req==10 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) startGps();
        else status.setText("برای کارکرد برنامه، مجوز مکان لازم است");
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if(lm!=null) lm.removeUpdates(listener);
    }
}
