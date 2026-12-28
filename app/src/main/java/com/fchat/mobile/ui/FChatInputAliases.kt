package com.fchat.mobile.ui

/** Bridges the UI calls vm.setEmail / vm.setCode to the view model input handlers. */
fun FChatViewModel.setEmail(value: String) = updateEmailInput(value)

fun FChatViewModel.setCode(value: String) = updateCodeInput(value)
