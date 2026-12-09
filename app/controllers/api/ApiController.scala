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

package controllers.api

import config.FrontendAppConfig
import controllers.AlfController
import forms.ALFForms
import model.v2.{JourneyConfigV2, JourneyDataV2, ManualAddressEntryConfig}
import model.v2.ManualAddressEntryConfig.reads
import play.api.Logger
import play.api.libs.json.{Json, OWrites, Reads}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, MessagesRequest}
import play.mvc.Http.HeaderNames
import services.{IdGenerationService, JourneyRepository}
import utils.RelativeOrAbsoluteWithHostnameFromAllowlist

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Try}

@Singleton
class ApiController @Inject()(journeyRepository: JourneyRepository,
                              idGenerationService: IdGenerationService,
                              config: FrontendAppConfig,
                              controllerComponents: MessagesControllerComponents)
                             (override implicit val ec: ExecutionContext)
  extends AlfController(journeyRepository, controllerComponents) {

  val logger: Logger = Logger(this.getClass)
  val addressLookupEndpoint: String = config.addressLookupEndpoint

  private def uuid: String = idGenerationService.uuid

  private val policy = new RelativeOrAbsoluteWithHostnameFromAllowlist(config.allowedHosts, config.environment)

  case class InitFailure(reason: String)

  object InitFailure {
    implicit val writes: OWrites[InitFailure] = Json.writes[InitFailure]
  }

  def initWithLegacyConfigV2: Action[JourneyConfigV2] =
    Action.async(parse.json[JourneyConfigV2]) { implicit req =>
      initWithConfig
    }

  def initWithConfigV2: Action[JourneyConfigV2] =
    given Reads[ManualAddressEntryConfig] = reads
    Action.async(parse.json[JourneyConfigV2]) { implicit req => initWithConfig }

  private def initWithConfig(using req: MessagesRequest[JourneyConfigV2]) = {
    val id = uuid

    val timeoutRedirectUrl = req.body.options.timeoutConfig.map(_.timeoutUrl)
    val timeoutKeepAliveUrl = req.body.options.timeoutConfig.flatMap(_.timeoutKeepAliveUrl)
    val signOutUrl = req.body.options.signOutHref

    val redirectPolicyResult = timeoutRedirectUrl.map { url =>
      Try {
        policy.url(url)
      }
    }
    val keepAlivePolicyResult = timeoutKeepAliveUrl.map { url =>
      Try {
        policy.url(url)
      }
    }
    val signoutPolicyResult = signOutUrl.map { url =>
      Try {
        policy.url(url)
      }
    }
    (redirectPolicyResult, keepAlivePolicyResult, signoutPolicyResult) match {
      case (Some(Failure(_)), _, _) | (_, Some(Failure(_)), _) | (_, _, Some(Failure(_))) =>
        import InitFailure.writes
        Future.successful(BadRequest(Json.toJson(InitFailure("Config only allows relative or allow listed urls"))))
      case _ =>
        journeyRepository.putV2(id, JourneyDataV2(config = req.body))
          .map(_ => Accepted.withHeaders(HeaderNames.LOCATION -> s"$addressLookupEndpoint/lookup-address/$id/begin"))
    }
  }

  def confirmedV2: Action[AnyContent] = Action.async { implicit req =>
    ALFForms.confirmedForm.bindFromRequest().fold(
      _ => Future.successful(BadRequest),
      confirmed => {
        withJourneyV2(confirmed.id, NotFound) { journeyData =>
          journeyData.confirmedAddress match {
            case Some(ca) =>
              val details = ConfirmedResponseAddressDetails(ca.address.organisation, Some(ca.address.lines ++ ca.address.town), ca.address.postcode, ca.address.country, ca.address.poBox)

              (None, Ok(Json.toJson(ConfirmedResponseAddress(ca.auditRef, ca.id, details))))
            case _ => (None, NotFound)
          }
        }
      }
    )
  }

}
