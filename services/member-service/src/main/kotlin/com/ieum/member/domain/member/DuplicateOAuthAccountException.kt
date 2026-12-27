package com.ieum.member.domain.member

import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode

class DuplicateOAuthAccountException : BusinessException(ErrorCode.CONFLICT, "이미 가입된 OAuth 계정입니다.")
