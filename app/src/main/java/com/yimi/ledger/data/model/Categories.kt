package com.yimi.ledger.data.model

object Categories {
    const val TYPE_EXPENSE = "expense"
    const val TYPE_INCOME = "income"
    const val TYPE_TRANSFER = "transfer"

    // 保留旧的内部名称，避免历史账单失去分类。界面通过 displayName 显示更完整的一级分类名称。
    val EXPENSE = listOf(
        "餐饮", "交通", "购物", "居住", "通讯", "娱乐", "医疗",
        "学习教育", "人情往来", "美容美发", "母婴亲子", "宠物", "金融保险", "其他",
    )
    val INCOME = listOf(
        "工资", "兼职", "红包", "理财", "经营收入",
        "报销退款", "红包礼金", "其他收入", "其他",
    )

    val DISPLAY_NAMES = mapOf(
        "餐饮" to "餐饮食品",
        "交通" to "交通出行",
        "购物" to "购物消费",
        "居住" to "居住物业",
        "通讯" to "通讯网络",
        "娱乐" to "休闲娱乐",
        "医疗" to "医疗健康",
        "其他" to "其他支出",
        "工资" to "职业收入",
        "兼职" to "兼职副业",
        "红包" to "红包礼金",
        "理财" to "投资收益",
        "其他收入" to "其他收入",
        "转账" to "转账与账户",
    )

    val SUBCATEGORIES: Map<String, List<String>> = mapOf(
        "餐饮" to listOf("三餐外卖", "咖啡饮料", "零食水果", "食材买菜", "聚餐请客", "烟酒茶叶"),
        "交通" to listOf("公交地铁", "打车网约车", "长途出行", "加油充电", "停车过路", "养车维保", "违章罚款"),
        "购物" to listOf("服饰鞋包", "日用百货", "数码电器", "家居家装", "网购杂项", "大件耐用品"),
        "居住" to listOf("房租房贷", "水电燃气", "物业费", "维修装修", "购房"),
        "通讯" to listOf("手机话费", "宽带流量", "软件会员", "云存储"),
        "娱乐" to listOf("影音演出", "旅游度假", "运动户外", "游戏充值", "聚会休闲", "兴趣爱好"),
        "医疗" to listOf("门诊住院", "买药", "体检", "牙科眼科", "保健理疗"),
        "学习教育" to listOf("学费托育", "培训课程", "书籍文具", "考试报名"),
        "人情往来" to listOf("红包随礼", "送礼招待", "孝敬长辈", "公益慈善"),
        "美容美发" to listOf("理发造型", "美容护肤", "美甲美睫", "洗浴SPA", "医美"),
        "母婴亲子" to listOf("奶粉辅食", "日用洗护", "童装玩具", "教育托育", "亲子医疗"),
        "宠物" to listOf("宠物食品", "宠物用品", "宠物医疗", "洗护寄养"),
        "金融保险" to listOf("保险费", "利息手续费", "税费罚款", "投资亏损"),
        "其他" to listOf("待归类", "杂项支出", "意外损失"),
        "工资" to listOf("工资", "奖金", "加班费", "提成绩效", "年终奖", "补贴津贴", "公积金入账", "社保医保返还"),
        "兼职" to listOf("兼职劳务", "稿费设计费", "平台分成", "外包项目", "跑腿外快"),
        "理财" to listOf("存款利息", "股息分红", "基金收益", "股票收益", "理财收益", "房租收入", "版权版税"),
        "职业收入" to listOf("工资", "奖金", "加班费", "提成绩效", "年终奖", "补贴津贴", "公积金入账", "社保医保返还"),
        "兼职副业" to listOf("兼职劳务", "稿费设计费", "平台分成", "外包项目", "跑腿外快"),
        "投资收益" to listOf("存款利息", "股息分红", "基金收益", "股票收益", "理财收益", "房租收入", "版权版税"),
        "经营收入" to listOf("营业收入", "服务收入", "佣金", "合作分成"),
        "报销退款" to listOf("公司报销", "医保报销", "购物退款", "退货退款", "押金退回"),
        "红包礼金" to listOf("红包", "礼金", "压岁钱", "中奖"),
        "其他收入" to listOf("二手转卖", "废品回收", "政策补贴", "赔偿金", "借款收回", "意外之财"),
        "转账" to listOf("信用卡还款", "账户互转", "转出到理财", "理财赎回", "借出", "借入", "还款收回"),
    )

    fun of(type: String): List<String> = when (type) {
        TYPE_INCOME -> INCOME
        TYPE_TRANSFER -> listOf("转账")
        else -> EXPENSE
    }

    fun displayName(category: String): String = DISPLAY_NAMES[category] ?: category

    fun displayName(category: String, type: String?): String {
        if (type == TYPE_INCOME && category == "其他") return "其他收入"
        return displayName(category)
    }

    fun subcategoriesFor(category: String): List<String> = SUBCATEGORIES[category].orEmpty()

    fun guessSubcategory(category: String, text: String): String? =
        subcategoriesFor(category).firstOrNull { candidate ->
            text.contains(candidate) || text.contains(candidate.take(2))
        }

    fun normalize(type: String, category: String): String {
        if (type == TYPE_TRANSFER) return "转账"
        val allowed = of(type)
        return if (category in allowed) category else "其他"
    }

    fun isIncome(type: String): Boolean = type == TYPE_INCOME
    fun isTransfer(type: String): Boolean = type == TYPE_TRANSFER
}
