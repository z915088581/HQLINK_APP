package com.hqzl.car

/* 数据逐条移植自旧版 162 的急救呼叫页（用户自制数据） */
internal data class SosSub(val key: String, val label: String)
internal data class SosSpot(
    val id: String, val name: String, val tel: String, val addr: String,
    val lat: Double?, val lng: Double?,
    val tag: String = "", val sub: String = "", val kind: String = "",
)
internal data class SosCat(
    val key: String, val name: String, val sub: String, val icon: String, val tone: String,
    val hotline: String, val note: String = "",
    val hotlines: Map<String, String> = emptyMap(),
    val subcats: List<SosSub> = emptyList(),
    val spots: List<SosSpot> = emptyList(),
)

internal val SOS_CATS: List<SosCat> = listOf(
    SosCat(
        key = "traffic", name = "交警", sub = "交通事故报警", icon = "i-shield", tone = "blue",
        hotline = "122", note = "全国交通事故报警 122 · 高速公路报警救援 12122",
        spots = listOf(
            SosSpot("tr-lq", "和县交警大队姥桥中队", "0555-5582666", "安徽省马鞍山市和县郑蒲港新区镇淮路470号", 31.623305, 118.341346, tag = "24小时 · 最近"),
            SosSpot("tr-xb", "和县交警大队西埠中队", "0555-5371029", "安徽省马鞍山市和县西埠镇105省道西埠收费站处", 31.76746, 118.250769, tag = "交警中队"),
            SosSpot("tr-vh", "和县交警大队车辆管理所", "0555-5314996", "安徽省马鞍山市和县历阳镇西和路62号", 31.736398, 118.334572, tag = "车驾管业务"),
            SosSpot("tr-acc", "和县交警大队事故处理中队", "122", "安徽省马鞍山市和县历阳镇文昌北路228号", 31.725441, 118.369588, tag = "事故处理 · 24小时"),
        ),
    ),
    SosCat(
        key = "police", name = "派出所", sub = "报警求助 / 治安", icon = "i-user", tone = "indigo",
        hotline = "110", note = "全国报警求助 110 · 紧急情况可直接拨打",
        spots = listOf(
            SosSpot("po-gq", "功桥派出所", "0555-5302602", "安徽省马鞍山市和县功桥镇北大街3号", 31.571198, 118.195102, tag = "24小时 · 就近派出所"),
            SosSpot("po-lq", "姥桥派出所", "0555-5362110", "安徽省马鞍山市和县姥桥镇枝江路42号（镇淮花园四期北门对面）", 31.623659, 118.350557, tag = "24小时"),
            SosSpot("po-xb", "西埠派出所", "0555-5371049", "安徽省马鞍山市和县西埠镇346国道与振兴东街交叉口西320米", 31.768598, 118.273538, tag = "24小时"),
        ),
    ),
    SosCat(
        key = "insurance", name = "保险", sub = "车险报案 / 寿险服务", icon = "i-shield", tone = "green",
        hotline = "95518", note = "车险 24h 报案：人保 95518 · 太保 95500 · 平安 95511 · 国寿 95519 · 大地 95590 · 天安 95505 · 中华 95585 · 阳光 95510 · 华安 95556 · 太平 95589",
        hotlines = mapOf("picc" to "95518", "pingan" to "95511", "cpic" to "95500", "guoshou" to "95519", "dadi" to "95590", "tianan" to "95505", "taiping" to "95589", "xinhua" to "95567", "zhonghua" to "95585", "yangguang" to "95510", "huaan" to "95556"),
        subcats = listOf(SosSub("all", "全部"), SosSub("picc", "人保"), SosSub("pingan", "平安"), SosSub("cpic", "太保"), SosSub("guoshou", "国寿"), SosSub("dadi", "大地"), SosSub("tianan", "天安"), SosSub("taiping", "太平"), SosSub("xinhua", "新华"), SosSub("zhonghua", "中华"), SosSub("yangguang", "阳光"), SosSub("huaan", "华安")),
        spots = listOf(
            SosSpot("in-cpic", "太保产险和县支公司", "0555-5331627", "安徽省马鞍山市和县历阳镇安天国际城和州路商铺01-02号", 31.710233, 118.351673, tag = "24h报案 95500", sub = "cpic", kind = "auto"),
            SosSpot("in-cpic-mas", "太保产险马鞍山中心支公司", "0555-2367356", "安徽省马鞍山市雨山区经济技术开发区富马智赢科技园14栋7层", 31.6408, 118.505284, tag = "市级中支", sub = "cpic", kind = "auto"),
            SosSpot("in-pingan", "平安产险（滨河大道店）", "95511", "安徽省马鞍山市和县滨河大道印象滨河南3门西80米", 31.705941, 118.361195, tag = "24h报案 95511", sub = "pingan", kind = "auto"),
            SosSpot("in-pingan-mas", "平安产险马鞍山中心支公司", "0555-2342379", "安徽省马鞍山市花山区秀山大道999号汇金国际金融中心19层", 31.691093, 118.56248, tag = "市级中支", sub = "pingan", kind = "auto"),
            SosSpot("in-guoshou", "国寿财险和县支公司", "0555-2977168", "安徽省马鞍山市和县历阳镇华辰香格里拉和州路商铺12-14号", 31.705665, 118.352519, tag = "24h报案 95519", sub = "guoshou", kind = "auto"),
            SosSpot("in-guoshou-mas", "国寿财险马鞍山中心支公司", "0555-3707716", "安徽省马鞍山市雨山区商业步行街4号楼3楼", 31.677479, 118.498968, tag = "市级中支", sub = "guoshou", kind = "auto"),
            SosSpot("in-guoshou-life", "国寿寿险和县支公司", "0555-5314422", "安徽省马鞍山市和县历阳镇历阳中路3号", 31.715548, 118.363785, tag = "寿险 · 健康意外", sub = "guoshou", kind = "life"),
            SosSpot("in-dadi", "大地财险和县支公司", "0555-8881107", "安徽省马鞍山市和县郑蒲港新区姥桥公租商业2#楼6号门面房", 31.628521, 118.336764, tag = "24h报案 95590", sub = "dadi", kind = "auto"),
            SosSpot("in-dadi-mas", "大地财险马鞍山中心支公司", "0555-2225902", "安徽省马鞍山市雨山区印山东路690号", 31.663567, 118.532392, tag = "市级中支", sub = "dadi", kind = "auto"),
            SosSpot("in-tianan", "天安财险和县营销服务部", "0555-5337166", "安徽省马鞍山市和县滨河大道中段北侧印象滨河4#楼1号、2号商铺", 31.706344, 118.36278, tag = "车险 · 营业部", sub = "tianan", kind = "auto"),
            SosSpot("in-shenneng-mas", "申能财险马鞍山中心支公司", "0555-2110092", "安徽省马鞍山市雨山区印山西路666号三楼", 31.66366, 118.49452, tag = "原天安 · 市中支", sub = "tianan", kind = "auto"),
            SosSpot("in-picc", "人保财险和县支公司", "0555-5320808", "安徽省马鞍山市和县历阳镇陋室西街309号", 31.719266, 118.357215, tag = "24h报案 95518", sub = "picc", kind = "auto"),
            SosSpot("in-picc-mas", "人保财险马鞍山市分公司", "0555-2399280", "安徽省马鞍山市花山区慈湖河路与湖南东路交叉口南50米", 31.683809, 118.532358, tag = "市级分公司", sub = "picc", kind = "auto"),
            SosSpot("in-taiping", "太平财险和县支公司", "0555-7112290", "安徽省马鞍山市和县历阳镇碧桂园豪园商业一号楼102、103室", 31.734975, 118.344375, tag = "车险 · 营业部", sub = "taiping", kind = "auto"),
            SosSpot("in-tpl-life", "太平人寿和县支公司", "0555-5333520", "安徽省马鞍山市和县历阳镇中央花园11栋", 31.735962, 118.349933, tag = "寿险 · 健康险", sub = "taiping", kind = "life"),
            SosSpot("in-xh-life", "新华保险和县支公司", "0555-5329519", "安徽省马鞍山市和县历阳镇滨河大道印象滨河小区7号楼3号商铺", 31.706211, 118.363039, tag = "寿险 · 重疾医疗", sub = "xinhua", kind = "life"),
            SosSpot("in-xh-mas", "新华保险马鞍山中心支公司", "0555-2422066", "安徽省马鞍山市花山区湖南东路2899号财富广场1-701", 31.684005, 118.528151, tag = "市级中支 · 寿险", sub = "xinhua", kind = "life"),
            SosSpot("in-zhonghua-mas", "中华联合财险马鞍山中心支公司", "0555-2930222", "安徽省马鞍山市花山区家和花园6栋104、301-306", 31.667575, 118.520613, tag = "24h报案 95585", sub = "zhonghua", kind = "auto"),
            SosSpot("in-sun-life", "阳光人寿和县支公司", "0555-5330488", "安徽省马鞍山市和县历阳镇和州路九龙华庭133号", 31.712247, 118.352138, tag = "寿险 · 健康意外", sub = "yangguang", kind = "life"),
            SosSpot("in-sun-mas", "阳光人寿马鞍山中心支公司", "0555-8888605", "安徽省马鞍山市雨山区万达中心写字楼3栋20层2011-2015室", 31.657575, 118.505275, tag = "寿险 · 市中支", sub = "yangguang", kind = "life"),
            SosSpot("in-huaan-mas", "华安财险马鞍山中心支公司", "0555-2822377", "安徽省马鞍山市雨山区雨山西路205号鹏融大厦1113-1116室", 31.672728, 118.505142, tag = "24h报案 95556", sub = "huaan", kind = "auto"),
        ),
    ),
    SosCat(
        key = "hospital", name = "医院", sub = "急救 / 就近就医", icon = "i-med", tone = "red",
        hotline = "120", note = "全国急救电话 120 · 严重伤情先拨打 120",
        spots = listOf(
            SosSpot("ho-gq", "功桥镇中心卫生院", "0555-5301020", "安徽省马鞍山市和县功桥镇功桥街道新大街", 31.56828, 118.194182, tag = "最近 · 门急诊"),
            SosSpot("ho-lq", "姥桥镇中心卫生院", "0555-5560136", "安徽省马鞍山市和县姥桥镇姥桥街道新南路024县道", 31.603277, 118.310606, tag = "卫生院 · 24小时"),
            SosSpot("ho-zy", "和县中医院", "0555-5312471", "安徽省马鞍山市和县历阳镇历阳中路135号", 31.714609, 118.361701, tag = "中医 / 急诊"),
            SosSpot("ho-rm", "和县人民医院", "0555-5312453", "安徽省马鞍山市和县海峰路与禹锡路交叉口", 31.736842, 118.342117, tag = "二级甲等 · 综合医院"),
        ),
    ),
    SosCat(
        key = "dealer", name = "4S", sub = "红旗授权经销商", icon = "i-car", tone = "gold",
        hotline = "0555-8367555", note = "红旗授权 4S 店 · 售后 / 拖车救援可先联系就近门店",
        spots = listOf(
            SosSpot("de-jfl", "马鞍山金福联（一汽红旗4S店）", "0555-8367555", "安徽省马鞍山市雨山区湖西南路3380号2栋", 31.64033, 118.498817, tag = "最近 · 售后 0555-8367555"),
            SosSpot("de-wh", "芜湖宏祺（红旗体验中心）", "0553-2217799", "安徽省芜湖市鸠江经济开发区龙腾路63-17号", 31.378088, 118.459095, tag = "红旗授权 · 芜湖鸠江"),
        ),
    ),
    SosCat(
        key = "repair", name = "汽修", sub = "维修 / 保养 / 拖车", icon = "i-wrench", tone = "amber",
        hotline = "15151818789", note = "报价与救援请以门店电话确认为准",
        spots = listOf(
            SosSpot("re-thumb", "大拇指汽修保养服务中心", "15151818789", "安徽省马鞍山市和县功桥镇为民街1号", 31.568618, 118.195025, tag = "最近 · 维修/钣喷/洗车"),
            SosSpot("re-run", "润恒汽车维修保养服务中心", "0555-5301689", "安徽省马鞍山市和县功桥镇功桥街道121号", 31.568618, 118.195025, tag = "维修/保养"),
            SosSpot("re-cm", "巢马汽车维修有限公司", "18005557099", "安徽省马鞍山市和县姥桥镇206省道362号", 31.597312, 118.311604, tag = "综合维修 · 姥桥"),
            SosSpot("re-by", "百援汽车养护中心", "18856599551", "安徽省马鞍山市和县姥桥镇南凤园路363号", 31.600831, 118.312167, tag = "养护/美容 · 姥桥"),
        ),
    ),
)
