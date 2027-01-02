    private fun connectivityCard(): LinearLayout {
        fun capsule(
            icon: String,
            label: String,
            active: Boolean,
            accent: String,
            longAction: String? = null,
            click: () -> Unit
        ): LinearLayout {
            val tint = Color.parseColor(accent)

            val button = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(5), dp(2), dp(5))
                contentDescription = label
            }

            val background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (active) {
                    intArrayOf(
                        Color.argb(
                            150,
                            Color.red(tint),
                            Color.green(tint),
                            Color.blue(tint)
                        ),
                        Color.argb(
                            65,
                            Color.red(tint),
                            Color.green(tint),
                            Color.blue(tint)
                        )
                    )
                } else {
                    intArrayOf(
                        Color.parseColor("#353D4A"),
                        Color.parseColor("#202630")
                    )
                }
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(
                    dp(1),
                    if (active) tint else Color.parseColor("#334F6075")
                )
            }

            button.background = background

            val symbol = IconView(
                context,
                icon,
                if (active) Color.WHITE else Color.parseColor("#C4D0DE")
            )

            button.addView(
                symbol,
                LayoutParams(dp(22), dp(22))
            )

            val text = TextView(context).apply {
                this.text = label
                textSize = 9f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(
                    if (active) Color.WHITE
                    else Color.parseColor("#B5C2D3")
                )
            }

            button.addView(
                text,
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(4)
                }
            )

            button.setOnClickListener {
                click()
            }

            if (longAction != null) {
                button.setOnLongClickListener {
                    open(longAction)
                    true
                }
            }

            return button
        }

        fun capsuleRow(first: View, second: View): LinearLayout {
            return LinearLayout(context).apply {
                orientation = HORIZONTAL

                addView(
                    first,
                    LayoutParams(0, dp(58), 1f).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )

                addView(
                    second,
                    LayoutParams(0, dp(58), 1f).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
        }

        return LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = cardBg(26, "#B3151C26")

            addView(
                capsuleRow(
                    capsule(
                        icon = "wifi",
                        label = "واي فاي",
                        active = wifiOn(),
                        accent = "#40CFFF",
                        longAction = Settings.ACTION_WIFI_SETTINGS
                    ) {
                        open("android.settings.panel.action.WIFI")
                    },
                    capsule(
                        icon = "bluetooth",
                        label = "بلوتوث",
                        active = btOn(),
                        accent = "#8E9CFF",
                        longAction = Settings.ACTION_BLUETOOTH_SETTINGS
                    ) {
                        showBtList()
                    }
                ),
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                )
            )

            addView(
                capsuleRow(
                    capsule(
                        icon = "airplane",
                        label = "طيران",
                        active = airplaneOn(),
                        accent = "#FFB547"
                    ) {
                        open(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                    },
                    capsule(
                        icon = "hotspot",
                        label = "نقطة اتصال",
                        active = false,
                        accent = "#48DDB1"
                    ) {
                        open("android.settings.TETHER_SETTINGS")
                    }
                ),
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                )
            )
        }
    }
