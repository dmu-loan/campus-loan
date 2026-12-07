package kr.ac.dongyang.loan.global.error;

/** 모든 에러 응답의 본문. 프론트엔드는 message를 그대로 사용자에게 보여 줍니다. */
public record ErrorResponse(String message) {}
