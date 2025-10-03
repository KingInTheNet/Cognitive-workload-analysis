package com.example.strissfulquiz;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

public class NavigationActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation);

        Button lecturesBtn = findViewById(R.id.btn_view_lectures);
        Button test1Btn = findViewById(R.id.btn_test1);
        Button test2Btn = findViewById(R.id.btn_test2);
        Button backBtn = findViewById(R.id.btn_back);

        lecturesBtn.setOnClickListener(v -> {
            // Navigate to LectureActivity (you must create it)
            Intent intent = new Intent(NavigationActivity.this, LectureActivity.class);
            startActivity(intent);
        });

        test1Btn.setOnClickListener(v -> {
            // Navigate to Test1Activity (you must create it)
            Intent intent = new Intent(NavigationActivity.this, QuestionActivity.class);
            intent.putExtra("userName",getIntent().getStringExtra("userName"));
            startActivity(intent);
        });

        test2Btn.setOnClickListener(v -> {
            // Navigate to Test2Activity (you must create it)
            Intent intent = new Intent(NavigationActivity.this, QuestionActivity.class);
            intent.putExtra("userName",getIntent().getStringExtra("userName"));
            startActivity(intent);
        });

        backBtn.setOnClickListener(v -> {
            // Finish this activity and return to previous
            Intent intent = new Intent(NavigationActivity.this, NameEntryActivity.class);
            finish();
            startActivity(intent);
        });
    }
}