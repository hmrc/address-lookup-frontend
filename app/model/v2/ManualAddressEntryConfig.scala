/*
 * Copyright 2024 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package model.v2

import play.api.libs.functional.syntax.*
import play.api.libs.json.*
import play.api.libs.json.Reads.{max, min}

case class ManualAddressEntryConfig(
                                     line1MaxLength: Int = ManualAddressEntryConfig.defaultMax,
                                     line2MaxLength: Int = ManualAddressEntryConfig.defaultMax,
                                     line3MaxLength: Int = ManualAddressEntryConfig.defaultMax,
                                     townMaxLength: Int = ManualAddressEntryConfig.defaultMax,
                                     mandatoryFields: Option[MandatoryFieldsConfigModel] = None,
                                     maxLengthErrorMessages: Option[MaxLengthErrorMessages] = None,
                                     showOrganisationName: Boolean = true
                                   )

object ManualAddressEntryConfig {

  val defaultMax: Int = 255
  private val minLength: Int = 35

  private val constraints: Reads[Int] = min(minLength) ~> max(defaultMax)

  val reads: Reads[ManualAddressEntryConfig] = (
    (__ \ "line1MaxLength").readWithDefault[Int](defaultMax)(constraints) and
      (__ \ "line2MaxLength").readWithDefault[Int](defaultMax)(constraints) and
      (__ \ "line3MaxLength").readWithDefault[Int](defaultMax)(constraints) and
      (__ \ "townMaxLength").readWithDefault[Int](defaultMax)(constraints) and
      (__ \ "mandatoryFields").readNullable[MandatoryFieldsConfigModel] and
      (__ \ "maxLengthErrorMessages").readNullable[MaxLengthErrorMessages] and
      (__ \ "showOrganisationName").readWithDefault[Boolean](true)
    )(ManualAddressEntryConfig.apply _)

  def isLegacy(config: ManualAddressEntryConfig): Boolean =
    config.line1MaxLength < minLength ||
      config.line2MaxLength < minLength ||
      config.line3MaxLength < minLength ||
      config.townMaxLength < minLength

  private val legacyMinimumValueOfMaxLengthConfig: Int = 27
  private val legacyMinimumValueOfMaxLengthConfigForTown: Int = 18

  private val legacyConstraints: Reads[Int] = min(legacyMinimumValueOfMaxLengthConfig) ~> max(defaultMax)
  private val legacyTownConstraints: Reads[Int] = min(legacyMinimumValueOfMaxLengthConfigForTown) ~> max(defaultMax)

  implicit val legacyReads: Reads[ManualAddressEntryConfig] = (
    (__ \ "line1MaxLength").readWithDefault[Int](defaultMax)(legacyConstraints) and
      (__ \ "line2MaxLength").readWithDefault[Int](defaultMax)(legacyConstraints) and
      (__ \ "line3MaxLength").readWithDefault[Int](defaultMax)(legacyConstraints) and
      (__ \ "townMaxLength").readWithDefault[Int](defaultMax)(legacyTownConstraints) and
      (__ \ "mandatoryFields").readNullable[MandatoryFieldsConfigModel] and
      (__ \ "maxLengthErrorMessages").readNullable[MaxLengthErrorMessages] and
      (__ \ "showOrganisationName").readWithDefault[Boolean](true)
  )(ManualAddressEntryConfig.apply _)

  implicit val writes: Writes[ManualAddressEntryConfig] = Json.writes[ManualAddressEntryConfig]
}
