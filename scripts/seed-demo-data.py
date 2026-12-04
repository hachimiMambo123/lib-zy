#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成一套用于演示与验收的本地数据。

数据全部使用独立的 ID 段（文档 900001 起、用户 8201 起等），重复执行时只清理自己写入的数据。
文件会真实写入 MinIO 的 demo/ 前缀下，因此文档详情里的预览、下载可以直接使用。
"""

from __future__ import annotations

import hashlib
import io
import json
import subprocess
import tempfile
import uuid
import zipfile
from datetime import datetime, timedelta
from pathlib import Path

import pymysql
from docx import Document
from docx.shared import Pt, RGBColor
from minio import Minio
from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from PIL import Image, ImageDraw, ImageFont
from pptx import Presentation
from pptx.dml.color import RGBColor as PptxRGBColor
from pptx.util import Inches, Pt as PptxPt

ROOT = Path(__file__).resolve().parent.parent
ENV_FILE = ROOT / '.env.local'
BUCKET = 'doc-center'
OBJECT_PREFIX = 'demo/'

FONT_REGULAR = Path('C:/Windows/Fonts/msyh.ttc')
FONT_BOLD = Path('C:/Windows/Fonts/msyhbd.ttc')

# ID 段：避开初始化数据、接口测试与既有演示数据
DEPT_BASE = 8101
USER_BASE = 8201
CATEGORY_BASE = 8301
FIELD_BASE = 8401
TAG_BASE = 8501
PERMISSION_BASE = 8601
DOC_BASE = 900001
VERSION_BASE = 910001
FILE_BASE = 920001
BUSINESS_BASE = 930001
INSTANCE_BASE = 931001
TASK_BASE = 932001
APPROVAL_LOG_BASE = 933001
CHANGE_LOG_BASE = 940001
EXT_VALUE_BASE = 942001
ACCESS_LOG_BASE = 950001
OPER_LOG_BASE = 960001
LOGIN_LOG_BASE = 970001


def load_env() -> dict[str, str]:
    values: dict[str, str] = {}
    for line in ENV_FILE.read_text(encoding='utf-8').splitlines():
        text = line.strip()
        if not text or text.startswith('#') or '=' not in text:
            continue
        key, value = text.split('=', 1)
        values[key.strip()] = value.strip()
    return values


ENV = load_env()
NOW = datetime.now().replace(microsecond=0)
TODAY = NOW.replace(hour=0, minute=0, second=0)


def connect_db():
    return pymysql.connect(
        host=ENV.get('MYSQL_HOST', '127.0.0.1'),
        port=int(ENV.get('MYSQL_PORT', '3307')),
        # 优先用 MYSQL_ROOT_*（脚本要跨表写入与清理，teammate 用 root）；缺失时回退到
        # MYSQL_USER / MYSQL_PASSWORD（本机 doc_app 已授予 doc_center.* 全权限，足够）。
        user=ENV.get('MYSQL_ROOT_USER') or ENV.get('MYSQL_USER', 'root'),
        password=ENV.get('MYSQL_ROOT_PASSWORD') or ENV.get('MYSQL_PASSWORD', ''),
        database=ENV.get('MYSQL_DATABASE', 'doc_center'),
        charset='utf8mb4',
        autocommit=False,
    )


def insert(conn, table: str, row: dict) -> None:
    columns = ', '.join(f'`{name}`' for name in row)
    marks = ', '.join(['%s'] * len(row))
    sql = f'INSERT INTO `{table}` ({columns}) VALUES ({marks})'
    with conn.cursor() as cursor:
        cursor.execute(sql, list(row.values()))


def insert_many(conn, table: str, rows: list[dict]) -> None:
    if not rows:
        return
    columns = ', '.join(f'`{name}`' for name in rows[0])
    marks = ', '.join(['%s'] * len(rows[0]))
    sql = f'INSERT INTO `{table}` ({columns}) VALUES ({marks})'
    with conn.cursor() as cursor:
        cursor.executemany(sql, [list(row.values()) for row in rows])


def cleanup(conn) -> None:
    statements = [
        'UPDATE doc_document SET parent_document_id = NULL WHERE id BETWEEN 900001 AND 900999',
        'DELETE FROM wf_approval_log WHERE id BETWEEN 933001 AND 933999',
        'DELETE FROM wf_approval_task WHERE id BETWEEN 932001 AND 932999',
        'DELETE FROM wf_approval_instance WHERE id BETWEEN 931001 AND 931999',
        'DELETE FROM wf_business_record WHERE id BETWEEN 930001 AND 930999',
        'DELETE FROM doc_document_tag WHERE document_id BETWEEN 900001 AND 900999',
        'DELETE FROM doc_document_ext WHERE id BETWEEN 942001 AND 942999',
        'DELETE FROM doc_change_log WHERE id BETWEEN 940001 AND 940999',
        'DELETE FROM doc_access_log WHERE id BETWEEN 950001 AND 950999',
        'DELETE FROM doc_version WHERE document_id BETWEEN 900001 AND 900999',
        'DELETE FROM doc_document WHERE id BETWEEN 900001 AND 900999',
        'DELETE FROM doc_file_object WHERE id BETWEEN 920001 AND 920999',
        'DELETE FROM doc_permission_rule WHERE id BETWEEN 8601 AND 8699',
        'DELETE FROM doc_tag WHERE id BETWEEN 8501 AND 8599',
        'DELETE FROM doc_category_field WHERE id BETWEEN 8401 AND 8499',
        'DELETE FROM doc_category WHERE id BETWEEN 8301 AND 8399',
        'DELETE FROM sys_user_role WHERE user_id BETWEEN 8201 AND 8299',
        'DELETE FROM sys_user WHERE id BETWEEN 8201 AND 8299',
        'DELETE FROM sys_dept WHERE id BETWEEN 8101 AND 8199',
        'DELETE FROM sys_oper_log WHERE id BETWEEN 960001 AND 969999',
        'DELETE FROM sys_login_log WHERE id BETWEEN 970001 AND 979999',
        # 接口测试会留下测试账号的审计日志，演示前一并清掉，避免首页操作流水被测试数据顶高
        "DELETE FROM sys_oper_log WHERE operator_user_id >= 9000 OR operator_name LIKE '%测试%'",
        "DELETE FROM sys_login_log WHERE user_id >= 9000 OR username LIKE 'twd_%'",
        'DELETE FROM doc_access_log WHERE operator_user_id >= 9000',
        'DELETE FROM doc_change_log WHERE operator_user_id >= 9000',
        'DELETE FROM wf_approval_log WHERE operator_user_id >= 9000',
    ]
    with conn.cursor() as cursor:
        for statement in statements:
            cursor.execute(statement)


def dept_rows() -> list[dict]:
    names = [
        ('研发中心', 'RD', 8101),
        ('生产制造部', 'MFG', 8102),
        ('质量管理部', 'QA', 8103),
        ('供应链部', 'SCM', 8104),
        ('综合管理部', 'ADM', 8105),
    ]
    rows = []
    for index, (name, code, dept_id) in enumerate(names):
        rows.append({
            'id': dept_id,
            'parent_id': 1,
            'dept_name': name,
            'dept_code': code,
            'leader_user_id': USER_BASE + index,
            'sort_no': index + 3,
            'status': 1,
            'remark': '演示数据',
            'created_by': 1,
            'created_at': NOW - timedelta(days=220),
            'updated_by': 1,
            'updated_at': NOW - timedelta(days=30),
        })
    return rows


def user_rows(password_hash: str) -> tuple[list[dict], list[dict]]:
    # 第五位是角色 ID：默认普通用户(2)；少量账号分到其它需求角色（id 3~7，见 init-local-data.sql），
    # 让系统管理员/文档管理员/部门管理员/审批人员/审计人员都有可登录的演示账号；
    # 需要一个用户挂多个角色时第五位写元组（如 zhouyang 的普通用户+部门管理员）。
    # zhouyang(8207) 原为手工建的部门管理员测试账号，2026-11-27 收编进本脚本占位 8207；
    # 同日应要求扩充 31 个新用户（8208~8238，部门随机分布在 8 个部门），
    # 连同初始化的 admin / zhangsan，系统共 40 个用户。
    users = [
        ('liming', '李明', 8101, '结构工程师', 2),
        ('wangfang', '王芳', 8101, '研发主管', 2),
        ('zhaoqiang', '赵强', 8103, '质量工程师', 2),
        ('chenjing', '陈静', 8105, '文控专员', 2),
        ('liuyang', '刘洋', 8102, '工艺工程师', 2),
        ('zhoumin', '周敏', 8104, '采购主管', 2),
        ('zhouyang', '周洋', 2, '技术部管理员', (2, 5)),
        # ---- 8208 起为 2026-11-27 扩充：部门随机 ----
        ('sunqi', '孙琦', 8102, '机械工程师', 2),
        ('qianhao', '钱浩', 8101, '软件工程师', 2),
        ('wuyan', '吴燕', 8105, '行政专员', 2),
        ('zhenglei', '郑磊', 8104, '物流专员', 2),
        ('fengting', '冯婷', 8103, '检验员', 2),
        ('heyu', '何宇', 2, '网络工程师', 2),
        ('xujia', '徐佳', 3, '内审员', 7),
        ('dengpeng', '邓鹏', 8101, '前端工程师', 2),
        ('caiyun', '蔡芸', 8105, '文控主管', 4),
        ('panrui', '潘锐', 8102, '电气工程师', 2),
        ('tangmin', '唐敏', 8104, '采购专员', 2),
        ('dujiang', '杜江', 8103, '质量主管', 5),
        ('xiawei', '夏伟', 2, '技术审核员', 6),
        ('yeshan', '叶珊', 8101, '测试工程师', 2),
        ('lushuang', '卢霜', 8105, '前台文员', 2),
        ('hanbo', '韩波', 8102, '车间主任', 2),
        ('zhouting', '周婷', 8103, '检验工程师', 6),
        ('yangkai', '杨凯', 8104, '仓库主管', 2),
        ('qinrou', '秦柔', 3, '信息管理员', 3),
        ('shenlang', '沈浪', 1, '技术顾问', 2),
        ('lujun', '陆军', 8102, '设备工程师', 2),
        ('gaofang', '高芳', 8105, '行政主管', 7),
        ('linzhi', '林志', 8104, '供应链专员', 2),
        ('huangcheng', '黄成', 8103, '质量工程师', 2),
        ('liaoyun', '廖云', 8101, '后端工程师', 2),
        ('hexin', '贺鑫', 2, '数据库工程师', 2),
        ('guanwei', '管薇', 8105, '文控专员', 4),
        ('songming', '宋铭', 8102, '生产主管', 5),
        ('caili', '蔡丽', 3, '出纳', 2),
        ('yuanyang', '袁阳', 8101, '算法工程师', 6),
        ('dongxue', '董雪', 8103, '质量检验员', 2),
    ]
    rows = []
    role_rows = []
    for index, (username, real_name, dept_id, job_title, role_spec) in enumerate(users):
        rows.append({
            'id': USER_BASE + index,
            'username': username,
            'password': password_hash,
            'real_name': real_name,
            'mobile': f'1390000{index + 1:04d}',
            'email': f'{username}@example.com',
            'dept_id': dept_id,
            'job_title': job_title,
            'status': 1,
            'is_admin': 0,
            'last_login_time': NOW - timedelta(hours=index + 1),
            'remark': '演示数据',
            'created_by': 1,
            'created_at': NOW - timedelta(days=210),
            'updated_by': 1,
            'updated_at': NOW - timedelta(days=5),
        })
        role_ids = role_spec if isinstance(role_spec, tuple) else (role_spec,)
        for role_id in role_ids:
            role_rows.append({'user_id': USER_BASE + index, 'role_id': role_id})
    return rows, role_rows


def category_rows() -> list[dict]:
    rows = [
        (8301, 0, '项目资料', 'PRJ', 2, 5),
        (8302, 0, '产品资料', 'PROD', 2, 6),
        (8303, 1, '质量手册', 'QM', 5, 1),
        (8304, 1, '程序文件', 'PROC', 2, 2),
        (8305, 1, '质量记录', 'QR', 3, 3),
        (8306, 2, '技术标准', 'STD', 2, 4),
        (8308, 8301, '合同协议', 'CONTRACT', 4, 1),
        (8309, 8301, '验收资料', 'ACCEPT', 2, 2),
        (8310, 8301, '项目计划', 'PLAN', 5, 3),
        (8311, 8302, '产品样本', 'SAMPLE', 2, 1),
        (8312, 8302, '使用手册', 'MANUAL', 2, 2),
        (8313, 2, '设计变更', 'ECN', 2, 5),
        (8314, 1, '培训资料', 'TRAIN', 5, 4),
        (8315, 0, '供应商资料', 'SUPPLIER', 2, 7),
        (8316, 0, '设备资料', 'EQUIP', 2, 8),
    ]
    return [{
        'id': row[0],
        'parent_id': row[1],
        'category_name': row[2],
        'category_code': row[3],
        'version_rule_id': row[4],
        'description': f'{row[2]}归档分类',
        'status': 1,
        'sort_no': row[5],
        'created_by': 1,
        'created_at': NOW - timedelta(days=200),
        'updated_by': 1,
        'updated_at': NOW - timedelta(days=20),
    } for row in rows]


def field_rows() -> list[dict]:
    rows = [
        (8401, 21, 'drawingScale', '比例', 1, 0, 1, None),
        (8402, 21, 'material', '材料', 1, 0, 1, None),
        (8403, 22, 'processType', '工艺类型', 4, 1, 1, ['焊接', '机加', '装配', '表面处理']),
        (8404, 11, 'effectiveScope', '适用范围', 1, 0, 1, None),
        (8405, 8303, 'manualLevel', '手册层级', 4, 0, 1, ['一级', '二级', '三级']),
        (8406, 23, 'inspectionStage', '检验阶段', 4, 0, 1, ['来料', '过程', '成品', '出厂']),
        (8407, 8304, 'processOwner', '流程负责人', 1, 0, 1, None),
        (8408, 8308, 'contractType', '合同类型', 4, 0, 1, ['销售', '采购', '技术']),
    ]
    return [{
        'id': row[0],
        'category_id': row[1],
        'field_code': row[2],
        'field_name': row[3],
        'field_type': row[4],
        'is_required': row[5],
        'is_searchable': row[6],
        'sort_no': index + 1,
        'options_json': json.dumps(row[7], ensure_ascii=False) if row[7] else None,
        'status': 1,
        'created_at': NOW - timedelta(days=180),
        'updated_at': NOW - timedelta(days=20),
    } for index, row in enumerate(rows)]


def tag_rows() -> list[dict]:
    tags = [
        ('受控文件', '#a94f2f'),
        ('外来文件', '#557080'),
        ('重点产品', '#386454'),
        ('2026年度', '#a77a38'),
        ('已复核', '#6f8178'),
        ('客户提供', '#8c6f5a'),
        ('设计变更', '#a94a4a'),
        ('培训资料', '#b0846a'),
    ]
    return [{
        'id': TAG_BASE + index,
        'tag_name': name,
        'color': color,
        'created_by': 1,
        'created_at': NOW - timedelta(days=170),
        'updated_by': 1,
        'updated_at': NOW - timedelta(days=10),
    } for index, (name, color) in enumerate(tags)]


def document_data() -> list[dict]:
    docs = [
        dict(no='QM-001', name='质量手册', cat=8303, dept=8105, owner=8204, policy=3, conf=2, control=2,
             source=1, status=3, created_days=220, updated_hours=2, tags=[8501, 8504],
             ext={8405: '一级'}, versions=[
                 ('1.0', 1, 1, 3, False, 180, 'pdf', '首次发布'),
                 ('2.0', 2, 2, 3, False, 90, 'pdf', '换版修订'),
                 ('2.1', 3, 2, 3, True, 2, 'pdf', '修订文件控制条款'),
                 ('2.2', 4, 2, 2, False, 0, 'pdf', '增加数字化归档要求'),
             ]),
        dict(no='PROC-001', name='文件控制程序', cat=8304, dept=8105, owner=8204, policy=2, conf=2,
             control=2, source=1, status=3, created_days=205, updated_hours=30, tags=[8501],
             versions=[('1.0', 1, 1, 3, True, 5, 'docx', '首次发布')]),
        dict(no='PROC-002', name='记录控制程序', cat=8304, dept=8105, owner=8204, policy=2, conf=2,
             control=2, source=1, status=3, created_days=198, updated_hours=3, tags=[8501],
             versions=[
                 ('1.0', 1, 1, 3, False, 40, 'docx', '首次发布'),
                 ('1.1', 2, 2, 3, True, 0, 'docx', '补充电子记录保存期限'),
             ]),
        dict(no='PROC-003', name='内部审核控制程序', cat=8304, dept=8103, owner=8203, policy=2, conf=2,
             control=2, source=1, status=2, created_days=42, updated_hours=5, tags=[8503],
             versions=[('1.0', 1, 1, 2, False, 1, 'docx', '首次发布')]),
        dict(no='WI-001', name='内部审核作业指导书', cat=12, dept=8103, owner=8203, policy=2, conf=2,
             control=2, source=1, status=3, created_days=150, updated_hours=50, tags=[8501],
             versions=[('1.0', 1, 1, 3, True, 6, 'docx', '首次发布')]),
        dict(no='WI-002', name='设备维护保养规范', cat=12, dept=8102, owner=8205, policy=2, conf=1,
             control=1, source=1, status=4, created_days=230, updated_hours=72, tags=[],
             versions=[('1.0', 1, 1, 5, False, 120, 'docx', '设备更新后停用')]),
        dict(no='QR-001', name='管理评审记录表', cat=8305, dept=8105, owner=8204, policy=2, conf=2,
             control=1, source=1, status=5, created_days=220, updated_hours=240, tags=[8504],
             versions=[('1.0', 1, 1, 3, True, 45, 'xlsx', '年度评审记录归档')]),
        dict(no='STD-001', name='机械制图技术规范', cat=8306, dept=8101, owner=8201, policy=1, conf=1,
             control=1, source=1, status=3, created_days=260, updated_hours=96, tags=[8501],
             versions=[('1.0', 1, 1, 3, True, 4, 'pdf', '首次发布')]),
        dict(no='DWG-001', name='智能装配线总装图', cat=21, dept=8101, owner=8201, policy=3, conf=3,
             control=2, source=1, status=3, created_days=120, updated_hours=4, tags=[8501, 8503],
             ext={8401: '1:50', 8402: 'Q235B'},
             versions=[
                 ('1.0', 1, 1, 3, False, 30, 'dwg', '首次发布'),
                 ('1.1', 2, 2, 3, True, 0, 'dwg', '调整驱动站安装尺寸'),
             ]),
        dict(no='DWG-002', name='减速机箱体零件图', cat=21, dept=8101, owner=8201, policy=2, conf=3,
             control=2, source=1, status=3, created_days=118, updated_hours=8, parent='DWG-001',
             tags=[8503], ext={8401: '1:10', 8402: 'HT250'},
             versions=[('1.0', 1, 1, 3, True, 1, 'dwg', '首次发布')]),
        dict(no='DWG-003', name='传动轴加工图', cat=21, dept=8101, owner=8202, policy=2, conf=3,
             control=2, source=1, status=3, created_days=116, updated_hours=26, parent='DWG-001',
             tags=[8503, 8507], ext={8401: '1:5', 8402: '40Cr'},
             versions=[('1.0', 1, 1, 3, True, 1, 'dwg', '首次发布')]),
        dict(no='DWG-004', name='电控柜接线图', cat=21, dept=8101, owner=8202, policy=3, conf=2,
             control=2, source=1, status=3, created_days=110, updated_hours=12, tags=[8501],
             ext={8401: '1:20', 8402: '—'},
             versions=[
                 ('1.0', 1, 1, 5, False, 60, 'dwg', '旧版接线方案'),
                 ('2.0', 2, 2, 3, True, 2, 'dwg', '升级为总线控制方案'),
             ]),
        dict(no='CRAFT-001', name='焊接工艺规程', cat=22, dept=8102, owner=8205, policy=2, conf=2,
             control=2, source=1, status=3, created_days=140, updated_hours=40, tags=[8501],
             ext={8403: '焊接'}, versions=[('1.0', 1, 1, 3, True, 5, 'pdf', '首次发布')]),
        dict(no='CRAFT-002', name='机加工艺卡', cat=22, dept=8102, owner=8205, policy=2, conf=2,
             control=2, source=1, status=3, created_days=132, updated_hours=55, ext={8403: '机加'},
             versions=[('1.0', 1, 1, 3, True, 6, 'xlsx', '首次发布')]),
        dict(no='CRAFT-003', name='装配作业指导书', cat=22, dept=8102, owner=8205, policy=2, conf=2,
             control=2, source=1, status=3, created_days=128, updated_hours=7, parent='DWG-001',
             tags=[8503], ext={8403: '装配'},
             versions=[
                 ('1.0', 1, 1, 3, False, 35, 'docx', '首次发布'),
                 ('1.1', 2, 2, 3, True, 0, 'docx', '补充扭矩参数'),
             ]),
        dict(no='CRAFT-004', name='表面处理工艺规范', cat=22, dept=8102, owner=8205, policy=2, conf=2,
             control=2, source=1, status=3, created_days=100, updated_hours=90, ext={8403: '表面处理'},
             versions=[('1.0', 1, 1, 3, True, 4, 'pdf', '首次发布')]),
        dict(no='QC-001', name='来料检验规范', cat=23, dept=8103, owner=8203, policy=2, conf=2,
             control=2, source=1, status=3, created_days=160, updated_hours=60, ext={8406: '来料'},
             versions=[('1.0', 1, 1, 3, True, 3, 'pdf', '首次发布')]),
        dict(no='QC-002', name='成品检验规范', cat=23, dept=8103, owner=8203, policy=2, conf=2,
             control=2, source=1, status=3, created_days=155, updated_hours=1, tags=[8505],
             ext={8406: '成品'},
             versions=[
                 ('1.0', 1, 1, 3, False, 50, 'pdf', '首次发布'),
                 ('1.1', 2, 2, 3, True, 0, 'pdf', '增加出厂试验判定项'),
             ]),
        dict(no='QC-003', name='出厂试验报告模板', cat=23, dept=8103, owner=8203, policy=2, conf=2,
             control=1, source=1, status=3, created_days=88, updated_hours=20, ext={8406: '出厂'},
             versions=[('1.0', 1, 1, 3, True, 1, 'xlsx', '首次发布')]),
        dict(no='ECN-001', name='传动轴结构设计变更通知', cat=8313, dept=8101, owner=8201, policy=2,
             conf=3, control=2, source=1, status=2, created_days=9, updated_hours=6, tags=[8507],
             versions=[('2.0', 1, 2, 2, False, 1, 'docx', '轴肩尺寸调整')]),
        dict(no='PRJ-001', name='2026年度技术改进项目计划', cat=8310, dept=8101, owner=8202, policy=2,
             conf=2, control=1, source=1, status=3, created_days=70, updated_hours=36, tags=[8504],
             versions=[('1.0', 1, 1, 3, True, 6, 'xlsx', '首次发布')]),
        dict(no='CON-001', name='客户技术协议（华东项目）', cat=8308, dept=8104, owner=8206, policy=3,
             conf=3, control=2, source=2, status=3, created_days=55, updated_hours=48, tags=[8502, 8506],
             ext={8408: '技术'}, versions=[('1.0', 1, 1, 3, True, 4, 'pdf', '客户签署版归档')]),
        dict(no='ACC-001', name='智能装配线验收资料', cat=8309, dept=8102, owner=8205, policy=2, conf=2,
             control=1, source=1, status=1, created_days=3, updated_hours=10, tags=[],
             versions=[('1.0', 1, 1, 1, False, 0, 'zip', '验收资料汇总')]),
        dict(no='MAN-001', name='智能装配线使用说明书', cat=8312, dept=8101, owner=8202, policy=1,
             conf=1, control=1, source=1, status=3, created_days=80, updated_hours=24, tags=[8503],
             versions=[('1.0', 1, 1, 3, True, 5, 'pdf', '首次发布')]),
        dict(no='TRN-001', name='新员工质量意识培训', cat=8314, dept=8105, owner=8204, policy=1,
             conf=1, control=1, source=1, status=3, created_days=30, updated_hours=18, tags=[8504, 8508],
             versions=[('1.0', 1, 1, 3, True, 3, 'pptx', '首次发布')]),
        dict(no='SAMPLE-001', name='产品样本2026', cat=8311, dept=8104, owner=8206, policy=1, conf=1,
             control=1, source=1, status=3, created_days=45, updated_hours=14, tags=[8503],
             versions=[
                 ('1.0', 1, 1, 3, False, 20, 'jpg', '首次发布'),
                 ('1.1', 2, 2, 3, True, 0, 'jpg', '更新产品外观图'),
             ]),
        dict(no='DEMO-001', name='设备运行演示视频', cat=8316, dept=8102, owner=8205, policy=1, conf=1,
             control=1, source=1, status=3, created_days=25, updated_hours=28, tags=[8503],
             versions=[('1.0', 1, 1, 3, True, 5, 'mp4', '设备验收演示')]),
        dict(no='SUP-001', name='供应商年度评估表', cat=8315, dept=8104, owner=8206, policy=2, conf=2,
             control=1, source=1, status=5, created_days=240, updated_hours=300, tags=[8504],
             versions=[('1.0', 1, 1, 3, True, 40, 'xlsx', '年度评估归档')]),
        dict(no='CRAFT-005', name='喷涂工艺规范', cat=22, dept=8102, owner=8205, policy=2, conf=2,
             control=2, source=1, status=1, created_days=8, updated_hours=4, ext={8403: '表面处理'},
             versions=[('1.0', 1, 1, 4, False, 0, 'pdf', '首次提交')]),
    ]
    return docs


def content_type(ext: str) -> str:
    return {
        'pdf': 'application/pdf',
        'docx': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
        'doc': 'application/msword',
        'xlsx': 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        'pptx': 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
        'dwg': 'application/acad',
        'dxf': 'application/dxf',
        'jpg': 'image/jpeg',
        'jpeg': 'image/jpeg',
        'png': 'image/png',
        'mp4': 'video/mp4',
        'zip': 'application/zip',
        'txt': 'text/plain',
    }.get(ext, 'application/octet-stream')


def font(size: int, bold: bool = False):
    path = FONT_BOLD if bold and FONT_BOLD.exists() else FONT_REGULAR
    return ImageFont.truetype(str(path), size=size)


def make_cover_image(title: str, subtitle: str, meta: str, size=(1240, 1754)) -> Image.Image:
    image = Image.new('RGB', size, '#fffdf9')
    draw = ImageDraw.Draw(image)
    width, height = size
    draw.rectangle([0, 0, width, int(height * 0.12)], fill='#1e2f28')
    draw.rectangle([0, int(height * 0.12), int(width * 0.36), int(height * 0.12) + 8], fill='#a94f2f')
    draw.text((56, 40), 'DOCUMENT CONTROL', font=font(20, True), fill='#f8f1e6')
    draw.text((56, 78), '企业图文档管理系统', font=font(18), fill='#c9b9a2')
    draw.text((56, int(height * 0.2)), subtitle, font=font(22), fill='#a94f2f')
    draw.text((56, int(height * 0.26)), title, font=font(44, True), fill='#1e2f28')
    draw.line([56, int(height * 0.36), width - 56, int(height * 0.36)], fill='#ded5c6', width=2)
    draw.text((56, int(height * 0.4)), meta, font=font(22), fill='#45584f')
    for index in range(7):
        y = int(height * 0.48) + index * 64
        draw.line([56, y, width - 56 - (index % 3) * 90, y], fill='#e7dfd1', width=8)
    draw.rectangle([56, height - 180, width - 56, height - 172], fill='#e7dfd1')
    draw.text((56, height - 148), '本文件为系统演示样例，用于验证预览与下载链路。',
              font=font(18), fill='#87968e')
    version_label = meta.split('·')[0].replace('版本', '').strip()
    draw.text((width - 230, height - 148), 'VERSION ' + version_label,
              font=font(18, True), fill='#a94f2f')
    return image


def make_pdf(title: str, subtitle: str, meta: str) -> bytes:
    image = make_cover_image(title, subtitle, meta)
    buffer = io.BytesIO()
    image.save(buffer, format='PDF', resolution=150)
    return buffer.getvalue()


def make_docx(title: str, subtitle: str, meta: str) -> bytes:
    document = Document()
    style = document.styles['Normal']
    style.font.name = 'Microsoft YaHei'
    style.font.size = Pt(11)
    heading = document.add_heading(title, level=0)
    heading.runs[0].font.color.rgb = RGBColor(0x1E, 0x2F, 0x28)
    document.add_paragraph(subtitle).runs[0].font.color.rgb = RGBColor(0xA9, 0x4F, 0x2F)
    document.add_paragraph(meta)
    document.add_paragraph(
        '本文件用于演示企业图文档管理系统的版本管理、审批流转与在线预览能力，'
        '内容为示例信息，不包含真实业务数据。'
    )
    table = document.add_table(rows=1, cols=3)
    table.style = 'Light Grid Accent 1'
    for index, text in enumerate(['章节', '内容', '责任人']):
        table.rows[0].cells[index].text = text
    rows = [
        ('1', '目的与适用范围', '文控专员'),
        ('2', '职责与权限', '部门主管'),
        ('3', '流程与记录', '质量工程师'),
        ('4', '相关文件', '研发中心'),
    ]
    for row in rows:
        cells = table.add_row().cells
        for index, text in enumerate(row):
            cells[index].text = text
    buffer = io.BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def make_xlsx(title: str, subtitle: str, meta: str) -> bytes:
    workbook = Workbook()
    sheet = workbook.active
    sheet.title = '示例数据'
    sheet['A1'] = title
    sheet['A1'].font = Font(name='Microsoft YaHei', size=16, bold=True, color='1E2F28')
    sheet.merge_cells('A1:E1')
    sheet['A2'] = subtitle
    sheet['A2'].font = Font(name='Microsoft YaHei', size=11, color='A94F2F')
    sheet.merge_cells('A2:E2')
    headers = ['序号', '项目', '规格', '数量', '备注']
    header_fill = PatternFill('solid', fgColor='EFE8DA')
    for index, header in enumerate(headers, start=1):
        cell = sheet.cell(row=4, column=index, value=header)
        cell.font = Font(name='Microsoft YaHei', bold=True, color='3A5147')
        cell.fill = header_fill
        cell.alignment = Alignment(horizontal='center')
    rows = [
        (1, '总装底座', '1200×800', 2, 'Q235B'),
        (2, '减速机', 'RV-63', 2, '含安装法兰'),
        (3, '伺服电机', '1.5kW', 4, '带抱闸'),
        (4, '直线导轨', 'HGR20', 8, '预紧等级 P'),
        (5, '电控柜', '800×600×1800', 1, '含触摸屏'),
    ]
    for row_index, row in enumerate(rows, start=5):
        for column_index, value in enumerate(row, start=1):
            cell = sheet.cell(row=row_index, column=column_index, value=value)
            cell.font = Font(name='Microsoft YaHei', size=10)
    widths = [8, 24, 18, 10, 26]
    for index, width in enumerate(widths, start=1):
        sheet.column_dimensions[chr(64 + index)].width = width
    sheet['A12'] = meta
    sheet['A12'].font = Font(name='Microsoft YaHei', size=9, color='87968E')
    buffer = io.BytesIO()
    workbook.save(buffer)
    return buffer.getvalue()


def make_pptx(title: str, subtitle: str, meta: str) -> bytes:
    presentation = Presentation()
    presentation.slide_width = Inches(13.333)
    presentation.slide_height = Inches(7.5)
    slide = presentation.slides.add_slide(presentation.slide_layouts[6])
    background = slide.background.fill
    background.solid()
    background.fore_color.rgb = PptxRGBColor(0x1E, 0x2F, 0x28)
    box = slide.shapes.add_textbox(Inches(0.9), Inches(2.2), Inches(11.5), Inches(1.2))
    paragraph = box.text_frame.paragraphs[0]
    paragraph.text = title
    paragraph.font.size = PptxPt(40)
    paragraph.font.bold = True
    paragraph.font.color.rgb = PptxRGBColor(0xF8, 0xF1, 0xE6)
    box2 = slide.shapes.add_textbox(Inches(0.9), Inches(3.5), Inches(11.5), Inches(0.8))
    paragraph2 = box2.text_frame.paragraphs[0]
    paragraph2.text = subtitle
    paragraph2.font.size = PptxPt(18)
    paragraph2.font.color.rgb = PptxRGBColor(0xE7, 0xC9, 0xA8)
    slide2 = presentation.slides.add_slide(presentation.slide_layouts[6])
    title_box = slide2.shapes.add_textbox(Inches(0.8), Inches(0.6), Inches(11.8), Inches(0.8))
    title_paragraph = title_box.text_frame.paragraphs[0]
    title_paragraph.text = '培训要点'
    title_paragraph.font.size = PptxPt(28)
    title_paragraph.font.bold = True
    title_paragraph.font.color.rgb = PptxRGBColor(0x1E, 0x2F, 0x28)
    body_box = slide2.shapes.add_textbox(Inches(0.9), Inches(1.7), Inches(11.5), Inches(4.8))
    frame = body_box.text_frame
    frame.word_wrap = True
    points = [
        '文档先归档、后流转：分类与版本规则在创建时确定。',
        '发布前必须经过审批，驳回后修改并重新提交。',
        '历史版本只读保留，回滚会生成新的版本记录。',
        '访问、下载与变更都会写入审计日志。',
    ]
    for index, point in enumerate(points):
        paragraph = frame.paragraphs[0] if index == 0 else frame.add_paragraph()
        paragraph.text = point
        paragraph.font.size = PptxPt(18)
        paragraph.font.color.rgb = PptxRGBColor(0x3A, 0x51, 0x47)
        paragraph.space_after = PptxPt(16)
    buffer = io.BytesIO()
    presentation.save(buffer)
    return buffer.getvalue()


def make_image(title: str, subtitle: str, meta: str, ext: str) -> bytes:
    image = make_cover_image(title, subtitle, meta, size=(1200, 800))
    buffer = io.BytesIO()
    image.save(buffer, format='JPEG' if ext in ('jpg', 'jpeg') else 'PNG', quality=88)
    return buffer.getvalue()


def make_zip(title: str, subtitle: str, meta: str) -> bytes:
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, 'w', zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('readme.txt', f'{title}\n{subtitle}\n{meta}\n系统演示资料。')
        archive.writestr('清单.csv', '序号,资料名称,份数\n1,总装图,1\n2,检验记录,1\n3,合格证,1\n')
    return buffer.getvalue()


def make_mp4(title: str, subtitle: str, meta: str) -> bytes:
    try:
        import imageio_ffmpeg

        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
        with tempfile.TemporaryDirectory() as directory:
            cover = Path(directory) / 'cover.png'
            output = Path(directory) / 'demo.mp4'
            make_cover_image(title, subtitle, meta, size=(960, 540)).save(cover, format='PNG')
            subprocess.run(
                [ffmpeg, '-y', '-loop', '1', '-i', str(cover), '-t', '2', '-r', '24',
                 '-pix_fmt', 'yuv420p', '-vf', 'scale=640:360', str(output)],
                check=True,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
            return output.read_bytes()
    except Exception:
        return b'FAKE-MP4-DEMO'


def make_file(ext: str, title: str, subtitle: str, meta: str) -> bytes:
    if ext == 'pdf':
        return make_pdf(title, subtitle, meta)
    if ext == 'docx':
        return make_docx(title, subtitle, meta)
    if ext == 'xlsx':
        return make_xlsx(title, subtitle, meta)
    if ext == 'pptx':
        return make_pptx(title, subtitle, meta)
    if ext in ('jpg', 'jpeg', 'png'):
        return make_image(title, subtitle, meta, ext)
    if ext == 'zip':
        return make_zip(title, subtitle, meta)
    if ext == 'mp4':
        return make_mp4(title, subtitle, meta)
    if ext in ('dwg', 'dxf'):
        return (
            'DEMO DRAWING\n'
            f'TITLE: {title}\n'
            f'SUBTITLE: {subtitle}\n'
            f'META: {meta}\n'
            'NOTE: 演示用占位图纸，不包含真实设计数据。\n'
        ).encode('utf-8')
    return f'{title}\n{subtitle}\n{meta}\n'.encode('utf-8')


def seed() -> None:
    print('连接数据库与对象存储 ...', flush=True)
    conn = connect_db()
    minio = Minio(
        ENV.get('MINIO_ENDPOINT', 'http://127.0.0.1:9000').replace('http://', '').replace('https://', ''),
        access_key=ENV.get('MINIO_ROOT_USER'),
        secret_key=ENV.get('MINIO_ROOT_PASSWORD'),
        secure=False,
    )
    if not minio.bucket_exists(BUCKET):
        minio.make_bucket(BUCKET)

    print('清理上一次写入的演示数据 ...', flush=True)
    cleanup(conn)
    for item in minio.list_objects(BUCKET, prefix=OBJECT_PREFIX, recursive=True):
        minio.remove_object(BUCKET, item.object_name)
    conn.commit()

    password_hash = '$2a$10$mbq9yygQXKvwJIaWawvTUe.MXuLo.KYXnPq7eEYcIGTKOqVCnzRMS'

    departments = dept_rows()
    users, user_roles = user_rows(password_hash)
    categories = category_rows()
    fields = field_rows()
    tags = tag_rows()
    docs = document_data()

    # 先分配文档、版本、文件 ID，便于后续互相引用
    doc_ids = {}
    for index, doc in enumerate(docs):
        doc['id'] = DOC_BASE + index
        doc_ids[doc['no']] = doc['id']
    version_id = VERSION_BASE
    file_id = FILE_BASE
    for doc in docs:
        doc['version_rows'] = []
        for version in doc['versions']:
            version_no, seq, version_type, status, current, days, ext, summary = version
            created = NOW - timedelta(days=days, minutes=20 + seq * 7) if days > 0 else NOW - timedelta(minutes=25 + seq * 9)
            if days == 0 and created < TODAY:
                created = TODAY + timedelta(minutes=20 + seq * 7)
            doc['version_rows'].append({
                'id': version_id,
                'no': version_no,
                'seq': seq,
                'type': version_type,
                'status': status,
                'current': current,
                'ext': ext,
                'summary': summary,
                'created_at': created,
                'file_id': file_id,
            })
            version_id += 1
            file_id += 1

    print(f'生成并上传 {file_id - FILE_BASE} 个演示文件 ...', flush=True)
    uploaded_keys: list[str] = []
    file_rows: list[dict] = []
    version_rows: list[dict] = []
    for doc in docs:
        owner_name = next(row['real_name'] for row in users if row['id'] == doc['owner'])
        for version in doc['version_rows']:
            title = doc['name']
            subtitle = f"{doc['no']} · 版本 {version['no']}"
            meta = f"版本 {version['no']} · {version['summary']}"
            content = make_file(version['ext'], title, subtitle, meta)
            ext = version['ext']
            object_key = f"{OBJECT_PREFIX}{NOW:%Y%m}/{uuid.uuid4().hex}.{ext}"
            stored_name = object_key.rsplit('/', 1)[-1]
            minio.put_object(
                BUCKET,
                object_key,
                io.BytesIO(content),
                length=len(content),
                content_type=content_type(ext),
            )
            uploaded_keys.append(object_key)
            file_rows.append({
                'id': version['file_id'],
                'bucket_name': BUCKET,
                'object_key': object_key,
                'original_file_name': f"{doc['no']}-{version['no']}.{ext}",
                'stored_file_name': stored_name,
                'file_ext': ext,
                'content_type': content_type(ext),
                'file_size': len(content),
                'file_md5': hashlib.md5(content).hexdigest(),
                'file_sha256': hashlib.sha256(content).hexdigest(),
                'upload_status': 1,
                'storage_type': 1,
                'created_by': doc['owner'],
                'created_at': version['created_at'],
                'updated_at': version['created_at'],
            })
            approval_status = {3: 2, 2: 3, 4: 4}.get(version['status'], 1)
            version_rows.append({
                'id': version['id'],
                'document_id': doc['id'],
                'version_no': version['no'],
                'version_seq': version['seq'],
                'version_type': version['type'],
                'change_summary': version['summary'],
                'file_id': version['file_id'],
                'preview_file_id': version['file_id'] if ext in ('pdf', 'docx', 'xlsx', 'pptx', 'jpg', 'jpeg', 'png') else None,
                'file_upload_status': 2,
                'file_upload_error': None,
                'file_uploaded_at': version['created_at'],
                'status': version['status'],
                'is_current': 1 if version['current'] else 0,
                'publish_time': version['created_at'] + timedelta(minutes=10) if version['status'] == 3 else None,
                'published_by': doc['owner'] if version['status'] == 3 else None,
                'approval_status': approval_status,
                'created_by': doc['owner'],
                'created_at': version['created_at'],
                'updated_by': doc['owner'],
                'updated_at': version['created_at'],
            })
        doc['owner_name'] = owner_name

    print('写入部门、用户、分类与标签 ...', flush=True)
    insert_many(conn, 'sys_dept', departments)
    insert_many(conn, 'sys_user', users)
    insert_many(conn, 'sys_user_role', user_roles)
    insert_many(conn, 'doc_category', categories)
    insert_many(conn, 'doc_category_field', fields)
    insert_many(conn, 'doc_tag', tags)

    print('写入文档与版本 ...', flush=True)
    doc_rows: list[dict] = []
    for doc in docs:
        current_version = next((item for item in doc['version_rows'] if item['current']), None)
        last_version = doc['version_rows'][-1]
        updated_at = max(NOW - timedelta(hours=doc['updated_hours']), last_version['created_at'])
        doc_rows.append({
            'id': doc['id'],
            'doc_no': doc['no'],
            'doc_name': doc['name'],
            'drawing_no': f"{doc['no']}-A" if doc['cat'] in (21, 22, 23) else None,
            'parent_document_id': doc_ids.get(doc.get('parent')),
            'category_id': doc['cat'],
            'dept_id': doc['dept'],
            'owner_user_id': doc['owner'],
            'version_rule_id': None,
            'access_policy': doc['policy'],
            'keywords': f"{doc['name']},{doc['no']}",
            'confidentiality_level': doc['conf'],
            'control_level': doc['control'],
            'status': doc['status'],
            'lock_status': 0,
            'current_version_id': current_version['id'] if current_version else None,
            'latest_version_no': current_version['no'] if current_version else last_version['no'],
            'effective_date': current_version['created_at'] if current_version else None,
            'expiry_date': current_version['created_at'] + timedelta(days=365) if current_version else None,
            'source_type': doc['source'],
            'description': f"{doc['name']}，由{doc['owner_name']}负责维护。",
            'version': 0,
            'created_by': doc['owner'],
            'created_at': NOW - timedelta(days=doc['created_days']),
            'updated_by': doc['owner'],
            'updated_at': updated_at,
        })
    insert_many(conn, 'doc_file_object', file_rows)
    insert_many(conn, 'doc_document', doc_rows)
    insert_many(conn, 'doc_version', version_rows)

    ext_rows: list[dict] = []
    ext_id = EXT_VALUE_BASE
    for doc in docs:
        for field_id, value in doc.get('ext', {}).items():
            ext_rows.append({
                'id': ext_id,
                'document_id': doc['id'],
                'field_id': field_id,
                'field_value': value,
                'created_at': NOW - timedelta(days=20),
                'updated_at': NOW - timedelta(days=2),
            })
            ext_id += 1
    insert_many(conn, 'doc_document_ext', ext_rows)

    tag_links = []
    for doc in docs:
        for tag_id in doc.get('tags', []):
            tag_links.append({
                'document_id': doc['id'],
                'tag_id': tag_id,
                'created_at': NOW - timedelta(days=15),
            })
    insert_many(conn, 'doc_document_tag', tag_links)

    print('写入权限规则 ...', flush=True)
    permissions = [
        (8601, 1, 2, 2, 2, 1, 1, 0, 0, 0, 0, 0),
        (8602, 1, 8301, 1, 2, 1, 1, 0, 0, 0, 0, 0),
        (8603, 2, doc_ids['CON-001'], 2, 8104, 1, 1, 0, 0, 0, 0, 0),
        (8604, 2, doc_ids['DWG-001'], 2, 8101, 1, 1, 1, 1, 1, 1, 1),
        (8605, 2, doc_ids['DWG-004'], 1, 2, 1, 1, 0, 0, 0, 0, 0),
        (8606, 2, doc_ids['QM-001'], 2, 8105, 1, 1, 0, 0, 0, 0, 0),
        (8607, 1, 8303, 2, 8103, 1, 1, 0, 0, 0, 0, 0),
        # 赵强与质量部同事可查看质量部门内的继承分类文档；部门数据范围仍限制到本部门。
        (8608, 1, 8304, 2, 8103, 1, 1, 0, 0, 0, 0, 0),
        (8609, 1, 12, 2, 8103, 1, 1, 0, 0, 0, 0, 0),
        (8610, 1, 23, 2, 8103, 1, 1, 0, 0, 0, 0, 0),
    ]
    permission_keys = {(row[1], row[2], row[3], row[4]) for row in permissions}
    next_permission_id = PERMISSION_BASE + len(permissions)
    for doc in docs:
        if doc['policy'] == 2:
            target_type = 1
            target_id = doc['cat']
        elif doc['policy'] == 3:
            target_type = 2
            target_id = doc_ids[doc['no']]
        else:
            continue

        # USER / DEPT_ADMIN see documents in their department; DOC_ADMIN / APPROVER
        # see all documents in their data scope. These are read-only ACL grants.
        subjects = [(2, doc['dept']), (1, 4), (1, 6)]
        for subject_type, subject_id in subjects:
            key = (target_type, target_id, subject_type, subject_id)
            if key in permission_keys:
                continue
            permissions.append((next_permission_id, *key, 1, 1, 0, 0, 0, 0, 0))
            permission_keys.add(key)
            next_permission_id += 1

    permission_rows = []
    for item in permissions:
        permission_rows.append({
            'id': item[0],
            'target_type': item[1],
            'target_id': item[2],
            'subject_type': item[3],
            'subject_id': item[4],
            'can_view': item[5],
            'can_download': item[6],
            'can_upload_version': item[7],
            'can_edit_meta': item[8],
            'can_publish': item[9],
            'can_approve': item[10],
            'can_void': item[11],
            'created_by': 1,
            'created_at': NOW - timedelta(days=60),
            'updated_by': 1,
            'updated_at': NOW - timedelta(days=10),
        })
    insert_many(conn, 'doc_permission_rule', permission_rows)

    print('写入审批流程 ...', flush=True)
    version_index = {}
    for doc in docs:
        for version in doc['version_rows']:
            version_index[(doc['no'], version['no'])] = (doc, version)

    approvals = [
        ('QM-001', '2.2', 'PENDING', 95, None, '数字化归档条款需要确认', None),
        ('PROC-003', '1.0', 'PENDING', 180, None, '新程序文件首次发布', None),
        ('ECN-001', '2.0', 'PENDING', 260, None, '设计变更需质量与生产共同确认', None),
        ('PROC-002', '1.1', 'APPROVED', 340, 130, '补充电子记录保存期限', '同意发布'),
        ('QC-002', '1.1', 'APPROVED', 260, 95, '增加出厂试验判定项', '同意发布，按要求执行'),
        ('CRAFT-005', '1.0', 'REJECTED', 220, 75, '喷涂工艺首次提交', '工艺参数不完整，请补充膜厚与固化温度后重新提交'),
        ('WI-001', '1.0', 'APPROVED', 1800, 1560, '作业指导书首次发布', '同意发布'),
        ('CRAFT-004', '1.0', 'APPROVED', 1700, 1500, '表面处理规范首次发布', '同意发布'),
    ]
    business_rows = []
    instance_rows = []
    task_rows = []
    approval_log_rows = []
    business_id = BUSINESS_BASE
    instance_id = INSTANCE_BASE
    task_id = TASK_BASE
    approval_log_id = APPROVAL_LOG_BASE
    approval_meta = {}
    for index, item in enumerate(approvals):
        doc_no, version_no, state, submitted_minutes, finished_minutes, reason, comment = item
        doc, version = version_index[(doc_no, version_no)]
        submitted_at = NOW - timedelta(minutes=submitted_minutes)
        finished_at = NOW - timedelta(minutes=finished_minutes) if finished_minutes else None
        status = {'PENDING': 2, 'APPROVED': 3, 'REJECTED': 4}[state]
        instance_status = {'PENDING': 3, 'APPROVED': 4, 'REJECTED': 5}[state]
        task_status = {'PENDING': 1, 'APPROVED': 2, 'REJECTED': 3}[state]
        approval_meta[(doc_no, version_no)] = {
            'state': state,
            'submitted_at': submitted_at,
            'finished_at': finished_at,
            'business_id': business_id,
        }
        business_rows.append({
            'id': business_id,
            'business_type': 'DOC_VERSION_PUBLISH',
            'business_id': version['id'],
            'business_no': doc['no'],
            'business_title': f"{doc['name']} {version_no}",
            'approval_enabled': 1,
            'approval_mode': 1,
            'provider_type': 1,
            'provider_config_id': None,
            'status': status,
            'current_instance_id': instance_id if state == 'PENDING' else None,
            'latest_instance_id': instance_id,
            'apply_reason': reason,
            'form_data_text': json.dumps({
                'docNo': doc['no'],
                'docName': doc['name'],
                'versionNo': version_no,
            }, ensure_ascii=False),
            'config_snapshot_text': json.dumps({
                'approvalEnabled': 1,
                'approvalMode': 1,
                'providerType': 1,
                'autoPublishAfterApproved': 0,
            }, ensure_ascii=False),
            'result_summary': comment if state != 'PENDING' else None,
            'approved_at': finished_at if state == 'APPROVED' else None,
            'rejected_at': finished_at if state == 'REJECTED' else None,
            'recalled_at': None,
            'closed_at': None,
            'created_by': doc['owner'],
            'created_name': doc['owner_name'],
            'created_at': submitted_at - timedelta(minutes=5),
            'updated_by': doc['owner'],
            'updated_name': doc['owner_name'],
            'updated_at': finished_at or submitted_at,
            'version': 0,
        })
        instance_rows.append({
            'id': instance_id,
            'business_record_id': business_id,
            'instance_no': f"INS-{NOW:%Y%m%d}-{index + 1:03d}",
            'request_id': f"REQ-DEMO-{NOW:%Y%m%d}-{index + 1:03d}",
            'approval_mode': 1,
            'provider_type': 1,
            'provider_config_id': None,
            'status': instance_status,
            'submit_status': 3,
            'starter_user_id': doc['owner'],
            'starter_name': doc['owner_name'],
            'current_approver_ids': '1',
            'current_approver_names': '超级管理员',
            'final_approver_id': 1 if state != 'PENDING' else None,
            'final_approver_name': '超级管理员' if state != 'PENDING' else None,
            'start_reason': reason,
            'approval_comment': comment if state != 'PENDING' else None,
            'started_at': submitted_at,
            'finished_at': finished_at,
            'last_sync_at': finished_at,
            'created_at': submitted_at - timedelta(minutes=5),
            'updated_at': finished_at or submitted_at,
            'version': 0,
        })
        task_rows.append({
            'id': task_id,
            'business_record_id': business_id,
            'approval_instance_id': instance_id,
            'provider_type': 1,
            'node_code': 'LOCAL_APPROVE',
            'node_name': '直属主管审批',
            'node_type': 'APPROVAL',
            'node_order': 1,
            'approver_user_id': 1,
            'approver_name': '超级管理员',
            'task_status': task_status,
            'action_result': {'APPROVED': 'PASS', 'REJECTED': 'REJECT'}.get(state),
            'comment_text': comment if state != 'PENDING' else None,
            'assigned_at': submitted_at + timedelta(minutes=1),
            'finished_at': finished_at,
            'created_at': submitted_at + timedelta(minutes=1),
            'updated_at': finished_at or submitted_at + timedelta(minutes=1),
            'version': 0,
        })
        for action, before, after, action_time, action_comment in [
            ('CREATE', '1', '2', submitted_at - timedelta(minutes=5), reason),
            ('SUBMIT', '2', '3', submitted_at, reason),
        ]:
            approval_log_rows.append({
                'id': approval_log_id,
                'business_record_id': business_id,
                'approval_instance_id': instance_id,
                'approval_task_id': task_id,
                'action_type': action,
                'action_source': 1,
                'operator_type': 1,
                'operator_user_id': doc['owner'],
                'operator_name': doc['owner_name'],
                'before_status': before,
                'after_status': after,
                'action_result': 'SUCCESS',
                'comment_text': action_comment,
                'created_at': action_time,
            })
            approval_log_id += 1
        if state != 'PENDING':
            approval_log_rows.append({
                'id': approval_log_id,
                'business_record_id': business_id,
                'approval_instance_id': instance_id,
                'approval_task_id': task_id,
                'action_type': 'APPROVE' if state == 'APPROVED' else 'REJECT',
                'action_source': 1,
                'operator_type': 1,
                'operator_user_id': 1,
                'operator_name': '超级管理员',
                'before_status': '3',
                'after_status': '4' if state == 'APPROVED' else '5',
                'action_result': 'SUCCESS',
                'comment_text': comment,
                'created_at': finished_at,
            })
            approval_log_id += 1
        business_id += 1
        instance_id += 1
        task_id += 1

    insert_many(conn, 'wf_business_record', business_rows)
    insert_many(conn, 'wf_approval_instance', instance_rows)
    insert_many(conn, 'wf_approval_task', task_rows)
    insert_many(conn, 'wf_approval_log', approval_log_rows)

    print('写入变更、访问、操作与登录日志 ...', flush=True)
    change_rows = []
    change_id = CHANGE_LOG_BASE
    for doc in docs:
        created_at = NOW - timedelta(days=doc['created_days'])
        change_rows.append({
            'id': change_id,
            'document_id': doc['id'],
            'version_id': None,
            'change_type': 'CREATE_DOC',
            'before_json': None,
            'after_json': json.dumps({'docNo': doc['no'], 'docName': doc['name'], 'status': doc['status']},
                                     ensure_ascii=False),
            'change_summary': '创建文档',
            'operator_user_id': doc['owner'],
            'operator_name': doc['owner_name'],
            'created_at': created_at,
        })
        change_id += 1
        for version in doc['version_rows']:
            change_rows.append({
                'id': change_id,
                'document_id': doc['id'],
                'version_id': version['id'],
                'change_type': 'UPLOAD_VERSION',
                'before_json': None,
                'after_json': json.dumps({'versionNo': version['no'], 'status': version['status']},
                                         ensure_ascii=False),
                'change_summary': f"上传版本 {version['no']}：{version['summary']}",
                'operator_user_id': doc['owner'],
                'operator_name': doc['owner_name'],
                'created_at': version['created_at'],
            })
            change_id += 1
            if version['status'] == 3:
                change_rows.append({
                    'id': change_id,
                    'document_id': doc['id'],
                    'version_id': version['id'],
                    'change_type': 'PUBLISH',
                    'before_json': json.dumps({'status': 1}, ensure_ascii=False),
                    'after_json': json.dumps({'status': 3, 'versionNo': version['no']}, ensure_ascii=False),
                    'change_summary': f"发布版本 {version['no']}",
                    'operator_user_id': doc['owner'],
                    'operator_name': doc['owner_name'],
                    'created_at': version['created_at'] + timedelta(minutes=10),
                })
                change_id += 1
        if doc['status'] == 4:
            change_rows.append({
                'id': change_id,
                'document_id': doc['id'],
                'version_id': None,
                'change_type': 'VOID',
                'before_json': json.dumps({'status': 3}, ensure_ascii=False),
                'after_json': json.dumps({'status': 4}, ensure_ascii=False),
                'change_summary': '设备更新后作废旧规范',
                'operator_user_id': doc['owner'],
                'operator_name': doc['owner_name'],
                'created_at': NOW - timedelta(hours=doc['updated_hours']),
            })
            change_id += 1
        if doc['status'] == 5:
            change_rows.append({
                'id': change_id,
                'document_id': doc['id'],
                'version_id': None,
                'change_type': 'ARCHIVE',
                'before_json': json.dumps({'status': 3}, ensure_ascii=False),
                'after_json': json.dumps({'status': 5}, ensure_ascii=False),
                'change_summary': '年度资料归档',
                'operator_user_id': doc['owner'],
                'operator_name': doc['owner_name'],
                'created_at': NOW - timedelta(hours=doc['updated_hours']),
            })
            change_id += 1
        for (approval_doc_no, approval_version_no), meta in approval_meta.items():
            if approval_doc_no != doc['no'] or meta['state'] == 'PENDING':
                continue
            change_rows.append({
                'id': change_id,
                'document_id': doc['id'],
                'version_id': version_index[(approval_doc_no, approval_version_no)][1]['id'],
                'change_type': 'APPROVE' if meta['state'] == 'APPROVED' else 'REJECT',
                'before_json': json.dumps({'status': 3}, ensure_ascii=False),
                'after_json': json.dumps({'status': 4 if meta['state'] == 'APPROVED' else 5},
                                         ensure_ascii=False),
                'change_summary': '审批通过' if meta['state'] == 'APPROVED' else '审批驳回',
                'operator_user_id': 1,
                'operator_name': '超级管理员',
                'created_at': meta['finished_at'],
            })
            change_id += 1

    extra_changes = [
        ('QM-001', 'UPDATE_META', NOW - timedelta(minutes=8), '补充适用范围与术语'),
        ('DWG-001', 'UPDATE_META', NOW - timedelta(minutes=18), '更新总装图安装尺寸'),
        ('QC-002', 'UPDATE_META', NOW - timedelta(minutes=28), '补充出厂试验判定项'),
    ]
    for doc_no, change_type, created_at, summary in extra_changes:
        doc = next(item for item in docs if item['no'] == doc_no)
        change_rows.append({
            'id': change_id,
            'document_id': doc['id'],
            'version_id': None,
            'change_type': change_type,
            'before_json': json.dumps({'docName': doc['name']}, ensure_ascii=False),
            'after_json': json.dumps({'docName': doc['name']}, ensure_ascii=False),
            'change_summary': summary,
            'operator_user_id': doc['owner'],
            'operator_name': doc['owner_name'],
            'created_at': created_at,
        })
        change_id += 1
    for (doc_no, version_no), meta in approval_meta.items():
        if meta['state'] != 'PENDING':
            continue
        doc = next(item for item in docs if item['no'] == doc_no)
        change_rows.append({
            'id': change_id,
            'document_id': doc['id'],
            'version_id': version_index[(doc_no, version_no)][1]['id'],
            'change_type': 'SUBMIT_APPROVAL',
            'before_json': json.dumps({'status': 1}, ensure_ascii=False),
            'after_json': json.dumps({'status': 2}, ensure_ascii=False),
            'change_summary': f'提交版本 {version_no} 审核',
            'operator_user_id': doc['owner'],
            'operator_name': doc['owner_name'],
            'created_at': meta['submitted_at'],
        })
        change_id += 1

    insert_many(conn, 'doc_change_log', change_rows)

    access_rows = []
    access_id = ACCESS_LOG_BASE
    published = [doc for doc in docs if doc['status'] in (3, 5)]
    operators = [row for row in users]
    for day in range(7):
        count = 8 if day == 0 else 9
        for index in range(count):
            doc = published[(day * 3 + index) % len(published)]
            operator = operators[(day + index) % len(operators)]
            version = next(item for item in doc['version_rows'] if item['current'])
            access_type = [1, 2, 3, 4][index % 4]
            created = NOW - timedelta(days=day, minutes=30 + index * 17)
            if created < TODAY and day == 0:
                created = TODAY + timedelta(minutes=30 + index * 11)
            access_rows.append({
                'id': access_id,
                'document_id': doc['id'],
                'version_id': version['id'] if access_type != 1 else None,
                'access_type': access_type,
                'operator_user_id': operator['id'],
                'operator_name': operator['real_name'],
                'ip': f'192.168.10.{20 + (day * 3 + index) % 60}',
                'result_status': 0 if day == 2 and index == 3 else 1,
                'fail_reason': '无下载权限' if day == 2 and index == 3 else None,
                'created_at': created,
            })
            access_id += 1
    insert_many(conn, 'doc_access_log', access_rows)

    oper_entries = [
        ('DOCUMENT', 'DOCUMENT_INSERT', 4),
        ('DOCUMENT', 'DOCUMENT_UPDATE', 5),
        ('DOCUMENT', 'DOCUMENT_EXT_UPDATE', 3),
        ('DOCUMENT', 'CATEGORY_UPDATE', 2),
        ('DOCUMENT', 'CATEGORY_FIELD_UPDATE', 2),
        ('DOCUMENT', 'VERSION_RULE_UPDATE', 1),
        ('DOCUMENT', 'PERMISSION_RULE_UPDATE', 1),
        ('DOCUMENT', 'TAG_UPDATE', 1),
        ('DOCUMENT', 'DOCUMENT_DELETE', 1),
        ('WORKFLOW', 'APPROVAL_SUBMIT', 3),
        ('WORKFLOW', 'APPROVAL_APPROVE', 2),
        ('WORKFLOW', 'APPROVAL_REJECT', 1),
        ('FILE', 'DOWNLOAD_DOCUMENT', 3),
        ('SYSTEM', 'USER_UPDATE', 2),
        ('SYSTEM', 'CONFIG_UPDATE', 1),
    ]
    oper_rows = []
    oper_id = OPER_LOG_BASE
    now_minute = max(int((NOW - TODAY).total_seconds() // 60), 60)
    cursor = 0
    for module, biz_type, quantity in oper_entries:
        for _ in range(quantity):
            operator = operators[cursor % len(operators)]
            created = TODAY + timedelta(minutes=min(480 + cursor * 9, max(now_minute - 2, 1)))
            failed = biz_type == 'DOCUMENT_DELETE' or (biz_type == 'CONFIG_UPDATE' and cursor == 31)
            oper_rows.append({
                'id': oper_id,
                'module_name': module,
                'biz_type': biz_type,
                'biz_id': docs[cursor % len(docs)]['id'],
                'operator_user_id': operator['id'],
                'operator_name': operator['real_name'],
                'request_uri': f'/api/demo/{biz_type.lower()}',
                'request_method': 'POST' if biz_type.startswith(('DOCUMENT', 'APPROVAL')) else 'GET',
                'request_param': None,
                'response_data': None,
                'operation_result': 0 if failed else 1,
                'error_msg': '演示失败分支' if failed else None,
                'ip': f'192.168.10.{30 + cursor % 50}',
                'created_at': created,
            })
            oper_id += 1
            cursor += 1
    yesterday_rows = []
    for index, row in enumerate(oper_rows[:22]):
        copy = dict(row)
        copy['id'] = oper_id + index
        copy['created_at'] = NOW - timedelta(days=1, minutes=40 + index * 13)
        copy['operation_result'] = 1
        copy['error_msg'] = None
        yesterday_rows.append(copy)
    insert_many(conn, 'sys_oper_log', oper_rows + yesterday_rows)

    login_rows = []
    login_id = LOGIN_LOG_BASE
    for index in range(14):
        user = [{'id': 1, 'username': 'admin', 'real_name': '超级管理员'}] + users
        target = user[index % len(user)]
        failed = index in (4, 11)
        login_rows.append({
            'id': login_id,
            'user_id': target['id'],
            'username': target['username'],
            'ip': f'192.168.10.{40 + index}',
            'user_agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/126.0 Safari/537.36',
            'login_result': 0 if failed else 1,
            'fail_reason': '密码错误' if failed else None,
            'created_at': TODAY + timedelta(minutes=min(450 + index * 23, max(now_minute - 1, 1))),
        })
        login_id += 1
    insert_many(conn, 'sys_login_log', login_rows)

    conn.commit()
    print('演示数据写入完成。', flush=True)
    print(f'文档 {len(doc_rows)} 份，版本 {len(version_rows)} 个，文件 {len(file_rows)} 个，'
          f'审批 {len(business_rows)} 条，变更日志 {len(change_rows)} 条，访问日志 {len(access_rows)} 条。',
          flush=True)


if __name__ == '__main__':
    try:
        seed()
    except Exception as exc:  # noqa: BLE001
        print(f'生成演示数据失败：{exc}', flush=True)
        raise
